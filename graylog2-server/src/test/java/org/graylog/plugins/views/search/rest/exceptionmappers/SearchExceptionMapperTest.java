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
package org.graylog.plugins.views.search.rest.exceptionmappers;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.jakarta.rs.json.JacksonXmlBindJsonProvider;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.Application;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.glassfish.jersey.server.ResourceConfig;
import org.glassfish.jersey.test.JerseyTest;
import org.glassfish.jersey.test.TestProperties;
import org.graylog.plugins.views.search.Query;
import org.graylog.plugins.views.search.elasticsearch.QueryParam;
import org.graylog.plugins.views.search.errors.QueryError;
import org.graylog.plugins.views.search.errors.SearchException;
import org.graylog.plugins.views.search.errors.SearchTypeError;
import org.graylog.plugins.views.search.errors.UnboundParameterError;
import org.graylog2.shared.bindings.GuiceInjectorHolder;
import org.graylog2.shared.bindings.providers.ObjectMapperProvider;
import org.graylog2.shared.rest.exceptionmappers.AnyExceptionClassMapper;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class SearchExceptionMapperTest extends JerseyTest {
    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapperProvider().get();
    private static final Query QUERY = Query.builder().id("query-id").build();

    @BeforeAll
    static void setUpInjector() {
        GuiceInjectorHolder.createInjector(Collections.emptyList());
    }

    @Override
    protected Application configure() {
        forceSet(TestProperties.CONTAINER_PORT, "0");
        return new ResourceConfig(Resource.class, AnyExceptionClassMapper.class, SearchExceptionMapper.class)
                .register(new JacksonXmlBindJsonProvider(OBJECT_MAPPER, JacksonXmlBindJsonProvider.DEFAULT_ANNOTATIONS));
    }

    @Test
    void unboundParameterReturnsBadRequestWithSearchError() throws Exception {
        final Response response = target("unbound-parameter").request(MediaType.APPLICATION_JSON_TYPE).get();

        assertThat(response.getStatus()).isEqualTo(400);
        final JsonNode body = OBJECT_MAPPER.readTree(response.readEntity(String.class));
        // Same type and message as the generic ApiError, which clients already handle.
        assertThat(body.path("type").asText()).isEqualTo("ApiError");
        assertThat(body.path("message").asText()).isEqualTo("Unbound required parameter used: source");

        final JsonNode searchError = body.path("search_error");
        assertThat(searchError.path("type").asText()).isEqualTo("unbound_parameter");
        assertThat(searchError.path("query_id").asText()).isEqualTo("query-id");
        assertThat(searchError.path("parameter").asText()).isEqualTo("source");
    }

    @Test
    void anyClientErrorReturnsBadRequest() {
        final Response response = target("other-client-error").request(MediaType.APPLICATION_JSON_TYPE).get();

        assertThat(response.getStatus()).isEqualTo(400);
    }

    @Test
    void serverErrorStaysInternalServerError() throws Exception {
        final Response response = target("search-type-error").request(MediaType.APPLICATION_JSON_TYPE).get();

        assertThat(response.getStatus()).isEqualTo(500);
        final JsonNode body = OBJECT_MAPPER.readTree(response.readEntity(String.class));
        assertThat(body.path("type").asText()).isEqualTo("ApiError");
        assertThat(body.path("message").asText()).isEqualTo("Search backend failed");
        assertThat(body.has("search_error")).isFalse();
    }

    @Path("/")
    @Produces(MediaType.APPLICATION_JSON)
    public static class Resource {
        @GET
        @Path("unbound-parameter")
        public Response unboundParameter() {
            final QueryParam param = QueryParam.create("source", List.of());
            throw new SearchException(new UnboundParameterError(QUERY, "source", Set.of(param)));
        }

        @GET
        @Path("other-client-error")
        public Response otherClientError() {
            throw new SearchException(new QueryError(QUERY, "Caused by the request") {
                @Override
                public boolean clientError() {
                    return true;
                }
            });
        }

        @GET
        @Path("search-type-error")
        public Response searchTypeError() {
            throw new SearchException(new SearchTypeError(QUERY, "search-type-id", "Search backend failed"));
        }
    }
}
