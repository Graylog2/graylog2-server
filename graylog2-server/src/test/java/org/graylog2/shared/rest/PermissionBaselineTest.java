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
package org.graylog2.shared.rest;

import org.graylog2.shared.rest.PermissionBaseline.Area;
import org.graylog2.shared.rest.PermissionCoverage.Endpoint;
import org.junit.jupiter.api.Test;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.fail;

/**
 * Fails when a REST endpoint of this module has no permission declaration and is not in the baseline, when its
 * declarations conflict, or when a baseline entry has a declaration now or no longer exists. A conflict is never
 * accepted into the baseline.
 * <p>
 * The baseline lists the endpoints that were undeclared when this test was added. It only shrinks. The test also
 * writes the permission declaration of every endpoint to {@code target/permission-coverage.tsv}. It scans the main
 * classes of this module, so test resources are not checked.
 * <p>
 * {@link PermissionBaselineFixtureTest} tests {@link PermissionBaseline} itself.
 */
class PermissionBaselineTest {
    private static final Logger LOG = LoggerFactory.getLogger(PermissionBaselineTest.class);
    private static final Path REPORT = Path.of("target", "permission-coverage.tsv");
    private static final Path BASELINE = Path.of("src", "test", "resources", "org", "graylog2", "shared", "rest", "permission-baseline");

    // Each area has its own file, so that changes that declare the endpoints of different areas never edit the same
    // file. Everything else goes to remaining.txt.
    private static final List<Area> AREAS = List.of(
            Area.of("org.graylog.collectors"),
            Area.of("org.graylog.events"),
            Area.of("org.graylog.plugins.pipelineprocessor"),
            Area.of("org.graylog.plugins.views"),
            Area.of("org.graylog.security"),
            Area.of("org.graylog2.contentstream"),
            Area.of("org.graylog2.rest.resources.HelloWorldResource"),
            Area.of("org.graylog2.rest.resources.cluster"),
            Area.of("org.graylog2.rest.resources.datanodes"),
            Area.of("org.graylog2.rest.resources.messages"),
            Area.of("org.graylog2.rest.resources.search"),
            Area.of("org.graylog2.rest.resources.streams"),
            Area.of("org.graylog2.rest.resources.suggestions"),
            Area.packageOnly("org.graylog2.rest.resources.system"),
            Area.of("org.graylog2.rest.resources.system.contentpacks"),
            Area.of("org.graylog2.rest.resources.system.debug"),
            Area.of("org.graylog2.rest.resources.system.field_types"),
            Area.of("org.graylog2.rest.resources.system.indexer"),
            Area.of("org.graylog2.rest.resources.system.indices"),
            Area.of("org.graylog2.rest.resources.system.inputs"),
            Area.of("org.graylog2.rest.resources.system.jobs"),
            Area.of("org.graylog2.rest.resources.system.logs"),
            Area.of("org.graylog2.rest.resources.system.lookup"),
            Area.of("org.graylog2.rest.resources.system.outputs"),
            Area.of("org.graylog2.rest.resources.system.processing"),
            Area.of("org.graylog2.rest.resources.tools"),
            Area.of("org.graylog2.rest.resources.users"),
            Area.of("org.graylog2.shared"),
            Area.of("org.graylog2.telemetry"),
            Area.of("org.graylog2.web"));

    @Test
    void permissionDeclarationsMatchTheBaseline() throws Exception {
        assertThat(Path.of("src", "test", "java"))
                .as("The test must run in the module directory, because the baseline path is relative to it")
                .isDirectory();
        final List<Endpoint> endpoints = PermissionCoverageReport.scanEndpoints(PermissionCoverage.class, "org.graylog", "org.graylog2");
        assertThat(endpoints).as("REST endpoints found by the scan of the main classes").isNotEmpty();

        PermissionCoverageReport.write(endpoints, REPORT);
        final long declared = endpoints.stream().filter(Endpoint::isDeclared).count();
        final long conflicts = endpoints.stream().filter(Endpoint::isConflict).count();
        LOG.info("Permission coverage: {} of {} endpoints declared, {} conflicts. Report: {}",
                declared, endpoints.size(), conflicts, REPORT.toAbsolutePath());

        new PermissionBaseline(BASELINE, AREAS).check(endpoints).ifPresent(message -> fail(message));
    }
}
