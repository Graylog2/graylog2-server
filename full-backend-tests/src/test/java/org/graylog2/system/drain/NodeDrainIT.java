/*
 * Copyright (C) 2020 Graylog, Inc.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the Server Side Public License, version 1,
 * as published by MongoDB, Inc.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * Server Side Public License for more details.
 *
 * You should have received a copy of the Server Side Public License
 * along with this program. If not, see
 * <http://www.mongodb.com/licensing/server-side-public-license>.
 */
package org.graylog2.system.drain;

import io.restassured.http.ContentType;
import org.graylog.testing.completebackend.FullBackendTest;
import org.graylog.testing.completebackend.GraylogBackendConfiguration;
import org.graylog.testing.completebackend.Lifecycle;
import org.graylog.testing.completebackend.apis.GraylogApis;
import org.graylog.testing.completebackend.apis.inputs.PortBoundGelfInputApi;
import org.graylog2.inputs.gelf.http.GELFHttpInput;
import org.graylog2.inputs.random.FakeHttpMessageInput;
import org.junit.jupiter.api.BeforeAll;

import java.time.Duration;
import java.util.Map;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.awaitility.Awaitility.waitAtMost;
import static org.graylog.testing.graylognode.NodeContainerConfig.GELF_HTTP_PORT;
import static org.graylog2.shared.utilities.StringUtils.f;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.everyItem;

/**
 * Drain mode can only be ended by restarting the node, so this test gets a backend of its own and runs all steps in
 * one test method.
 */
@GraylogBackendConfiguration(
        serverLifecycle = Lifecycle.CLASS,
        env = @GraylogBackendConfiguration.Env(key = "GRAYLOG_LB_RECOGNITION_PERIOD_SECONDS", value = "2")
)
class NodeDrainIT {
    private static final Duration TIMEOUT = Duration.ofSeconds(60);
    private static final String MESSAGE = "Sent before the node was drained";

    private static GraylogApis api;

    @BeforeAll
    static void beforeAll(GraylogApis graylogApis) {
        api = graylogApis;
    }

    @FullBackendTest
    void drainsTheNode() {
        final String nodeId = api.get("/system", 200).extract().path("node_id");
        final String gelfInputId = api.inputs().createGlobalInput("GELF HTTP", GELFHttpInput.class.getName(),
                Map.of("bind_address", "0.0.0.0", "port", GELF_HTTP_PORT));
        final PortBoundGelfInputApi gelf = api.gelf().createGelfHttpInput();
        gelf.postMessage(f("{\"short_message\": \"%s\", \"host\": \"example.org\"}", MESSAGE));

        api.get("/system/drain", 200)
                .body("draining", equalTo(false))
                .body("drained", equalTo(false))
                .body("lifecycle", equalTo("RUNNING"));

        // Start drain mode through the cluster proxy, like the UI does.
        final String drainingSince = api.post(f("/cluster/%s/drain", nodeId), 202)
                .body("draining", equalTo(true))
                .body("lifecycle", equalTo("DRAINING"))
                .body("load_balancer_status", equalTo("DEAD"))
                // Inputs keep running until load balancers had lb_recognition_period_seconds to notice.
                .body("inputs_stopped", equalTo(false))
                .extract().path("draining_since");

        assertLoadBalancerStatusIsDead();
        api.put("/system/lbstatus/override/alive", null, 409);

        waitAtMost(TIMEOUT).untilAsserted(() -> assertThat(inputState(gelfInputId)).isEqualTo("STOPPED"));

        // Inputs that are created or started while the node is draining do not run on it.
        final String generatorInputId = api.inputs().createGlobalInput("Created while draining",
                FakeHttpMessageInput.class.getName(), Map.of("sleep", 25, "sleep_deviation", 30, "source", "drain-it"));
        waitAtMost(TIMEOUT).untilAsserted(() -> assertThat(inputState(generatorInputId)).isEqualTo("STOPPED"));
        api.inputs().setRunningState(gelfInputId);
        await().during(Duration.ofSeconds(3))
                .atMost(Duration.ofSeconds(10))
                .until(() -> "STOPPED".equals(inputState(gelfInputId)));

        // Pausing and resuming message processing does not end drain mode.
        api.put("/system/processing/pause", null, 204);
        api.get("/system/drain", 200).body("lifecycle", equalTo("PAUSED"));
        assertLoadBalancerStatusIsDead();
        api.put("/system/processing/resume", null, 204);
        api.get("/system/drain", 200).body("lifecycle", equalTo("DRAINING"));

        // Starting drain mode again changes nothing.
        api.post("/system/drain", 202).body("draining_since", equalTo(drainingSince));

        // The node finishes the work it already accepted.
        waitAtMost(TIMEOUT).untilAsserted(() -> api.get("/system/drain", 200)
                .body("drained", equalTo(true))
                .body("inputs_stopped", equalTo(true))
                .body("running_inputs", equalTo(0))
                .body("pending_work.pending", everyItem(equalTo(0))));
        api.search().waitForMessage(MESSAGE);
        api.get(f("/cluster/%s/drain", nodeId), 200).body("drained", equalTo(true));

        // The node list, which the UI shows, marks the node as draining once the node pinged.
        waitAtMost(TIMEOUT).untilAsserted(() -> api.get("/system/cluster/nodes/paginated", 200)
                .rootPath(f("elements.find { it.node_id == '%s' }", nodeId))
                .body("is_draining", equalTo(true))
                .body("lifecycle", equalTo("DRAINING"))
                .body("lb_status", equalTo("DEAD")));
    }

    private static void assertLoadBalancerStatusIsDead() {
        given().spec(api.requestSpecification())
                .accept(ContentType.TEXT)
                .get("/system/lbstatus")
                .then()
                .statusCode(503)
                .body(equalTo("DEAD"));
    }

    private static String inputState(String inputId) {
        return given().spec(api.requestSpecification())
                .get("/system/inputstates/{inputId}", inputId)
                .then()
                .statusCode(200)
                .extract().path("state");
    }
}
