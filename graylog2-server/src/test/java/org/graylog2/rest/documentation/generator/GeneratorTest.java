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
package org.graylog2.rest.documentation.generator;

import com.codahale.metrics.annotation.Timed;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import com.fasterxml.jackson.annotation.JsonTypeName;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.jayway.jsonpath.ReadContext;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.DiscriminatorMapping;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Nullable;
import jakarta.validation.Valid;
import jakarta.ws.rs.BeanParam;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import org.graylog2.audit.jersey.NoAuditEvent;
import org.graylog2.plugin.database.users.User;
import org.graylog2.rest.PaginationParameters;
import org.graylog2.rest.resources.HelloWorldResource;
import org.graylog2.shared.ServerVersion;
import org.graylog2.shared.rest.documentation.generator.Generator;
import org.graylog2.shared.rest.documentation.generator.NoSubtypeUnion;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.OptionalLong;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class GeneratorTest {

    static ObjectMapper objectMapper;

    public record SampleEntity(@JsonProperty("type") String type) {}

    public record SampleResponse(@JsonProperty("foo") Optional<String> foo,
                                 @JsonProperty("entity") SampleEntity entity,
                                 @JsonProperty("another_entity") SampleEntity anotherEntity) {}

    public record OptionalProperties(@JsonProperty("required_value") String requiredValue,
                                     @JsonProperty("optional_map") Optional<Map<String, String>> optionalMap,
                                     @JsonProperty("optional_list") Optional<List<String>> optionalList,
                                     @JsonProperty("optional_entity") Optional<SampleEntity> optionalEntity,
                                     @JsonProperty("nullable_value") @Nullable String nullableValue,
                                     @JsonProperty("javax_nullable_value")
                                     @javax.annotation.Nullable String javaxNullableValue,
                                     @JsonProperty("required_nullable_value") @Nullable @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String requiredNullableValue,
                                     @JsonProperty("not_required_value") @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) boolean notRequiredValue,
                                     @JsonProperty("optional_int") OptionalInt optionalInt,
                                     @JsonProperty("optional_long") OptionalLong optionalLong,
                                     @JsonProperty("optional_double") OptionalDouble optionalDouble) {}

    public record NestedOptionalProperties(@JsonProperty("nested") OptionalProperties nested) {}

    @JsonTypeInfo(use = JsonTypeInfo.Id.NAME, include = JsonTypeInfo.As.EXISTING_PROPERTY, property = "type")
    @JsonSubTypes({@JsonSubTypes.Type(Circle.class), @JsonSubTypes.Type(Square.class)})
    @Schema(discriminatorProperty = "type", oneOf = {Circle.class, Square.class},
            discriminatorMapping = @DiscriminatorMapping(value = "circle", schema = Circle.class))
    public sealed interface Shape permits Circle, Square {}

    @JsonTypeName("circle")
    public record Circle(@JsonProperty("type") String type, @JsonProperty("radius") int radius) implements Shape {}

    @JsonTypeName("square")
    public record Square(@JsonProperty("type") String type, @JsonProperty("side") int side) implements Shape {}

    @JsonTypeInfo(use = JsonTypeInfo.Id.NAME, property = "kind")
    @JsonSubTypes({
            @JsonSubTypes.Type(value = SolidFill.class, name = "solid"),
            @JsonSubTypes.Type(value = PatternFill.class, name = "pattern"),
    })
    public interface Fill {}

    public record SolidFill(@JsonProperty("color") String color) implements Fill {}

    public record PatternFill(@JsonProperty("pattern") String pattern) implements Fill {}

    @NoSubtypeUnion
    @JsonTypeInfo(use = JsonTypeInfo.Id.NAME, property = "kind")
    @JsonSubTypes(@JsonSubTypes.Type(value = SolidStroke.class, name = "solid"))
    public interface Stroke {
        @JsonProperty("width")
        int width();
    }

    public record SolidStroke(@JsonProperty("width") int width) implements Stroke {}

    public record Drawing(@JsonProperty("main") Shape main, @JsonProperty("shapes") List<Shape> shapes,
                          @JsonProperty("fill") Fill fill, @JsonProperty("stroke") Stroke stroke) {}

    @Tag(name = "Drawings", description = "Returns polymorphic objects")
    @Path("/drawings")
    public class DrawingResource {
        @GET
        @Operation(summary = "A drawing")
        public Drawing drawing() {
            return null;
        }
    }

    @Tag(name = "Nested", description = "Returns nested objects")
    @Path("/nested")
    public class NestedResource {
        @GET
        @Operation(summary = "Nested optional properties")
        public NestedOptionalProperties nested() {
            return null;
        }
    }

    @Tag(name = "Sample", description = "An example REST resource")
    @Path("/sample")
    public class SampleResource {
        @GET
        @Timed
        @Operation(summary = "A few details about the Graylog node.")
        @Produces(MediaType.APPLICATION_JSON)
        public SampleResponse sample() {
            return null;
        }

        @GET
        @Path("/optional")
        @Operation(summary = "Optional properties")
        public OptionalProperties optional() {
            return null;
        }
    }

    @Tag(name = "Undocumented", description = "Parameters without OpenAPI annotations")
    @Path("/undocumented")
    public class UndocumentedParametersResource {
        @PUT
        @Path("/{id}/{name}")
        @Operation(summary = "Update")
        @NoAuditEvent("Test resource")
        public SampleEntity update(@PathParam("id") String id,
                                   @PathParam("name") String name,
                                   @QueryParam("variant") String variant,
                                   @Valid SampleEntity entity,
                                   @Context User user) {
            return null;
        }

        @GET
        @Operation(summary = "List")
        public List<SampleEntity> list(@Parameter(name = "pagination parameters") @BeanParam PaginationParameters paginationParameters) {
            return null;
        }
    }

    @BeforeAll
    public static void init() {
        objectMapper = new ObjectMapper();
        objectMapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        objectMapper.setPropertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE);
    }

    @Test
    public void testGenerateOverview() throws Exception {
        Generator generator = createGenerator(HelloWorldResource.class);
        Map<String, Object> result = generator.generateOverview();

        assertEquals(ServerVersion.VERSION.toString(), result.get("apiVersion"));
        assertEquals(Generator.EMULATED_SWAGGER_VERSION, result.get("swaggerVersion"));

        assertNotNull(result.get("apis"));
        assertTrue(((List) result.get("apis")).size() > 0);
    }

    @Test
    public void testGenerateForRoute() throws Exception {
        Generator generator = createGenerator(HelloWorldResource.class);
        Map<String, Object> result = generator.generateForRoute("/system", "http://localhost:12900/");
    }

    @Test
    public void testInnerClasses() throws Exception {
        final var generator = createGenerator(SampleResource.class);
        final var result = generator.generateForRoute("/sample", "http://localhost:12900/");
        assertThat(result).isNotNull();
        final var jsonResult = jsonPath(result);
        assertThat(jsonResult.read("$.apis[0].operations[0].nickname", String.class)).isEqualTo("sample");

        assertThat(jsonResult.read("$.models.GeneratorTest__SampleEntity.properties.type.type", String.class)).isEqualTo("string");
        assertThat(jsonResult.read("$.models.GeneratorTest__SampleResponse.properties.foo.type", String.class)).isEqualTo("string");
        assertThat(jsonResult.read("$.models.GeneratorTest__SampleResponse.properties.foo.required", String.class)).isEqualTo("false");
        assertThat(jsonResult.read("$.models.GeneratorTest__SampleResponse.properties.entity[\"$ref\"]", String.class)).isEqualTo("GeneratorTest__SampleEntity");
        assertThat(jsonResult.read("$.models.GeneratorTest__SampleResponse.properties.another_entity[\"$ref\"]", String.class)).isEqualTo("GeneratorTest__SampleEntity");
    }

    @Test
    public void marksOptionalPropertiesAsNotRequired() throws Exception {
        final var result = jsonPath(createGenerator(SampleResource.class).generateForRoute("/sample", "http://localhost:12900/"));
        final Map<String, Map<String, Object>> properties = result.read("$.models.GeneratorTest__OptionalProperties.properties");

        assertThat(properties.get("required_value")).doesNotContainKey("required");
        assertThat(properties.get("required_nullable_value")).doesNotContainKey("required");
        assertThat(properties).extractingByKeys("optional_map", "optional_list", "optional_entity", "nullable_value",
                        "javax_nullable_value", "not_required_value", "optional_int", "optional_long", "optional_double")
                .allSatisfy(property -> assertThat(property).containsEntry("required", false));
    }

    @Test
    public void marksOptionalPropertiesOfNestedObjectsAsNotRequired() throws Exception {
        final var result = jsonPath(createGenerator(NestedResource.class).generateForRoute("/nested", "http://localhost:12900/"));

        assertThat(result.read("$.models.GeneratorTest__OptionalProperties.properties.optional_map.required", Boolean.class)).isFalse();
        assertThat(result.read("$.models.GeneratorTest__OptionalProperties.properties.optional_entity.required", Boolean.class)).isFalse();
    }

    @Test
    public void includesParametersWithoutOpenApiAnnotations() throws Exception {
        final var result = jsonPath(createGenerator(UndocumentedParametersResource.class).generateForRoute("/undocumented", "http://localhost:12900/"));

        final List<Map<String, Object>> parameters = result.read("$.apis[?(@.path == '/undocumented/{id}/{name}')].operations[0].parameters[*]");
        assertThat(parameters).extracting(p -> p.get("name"), p -> p.get("paramType"), p -> p.get("required"))
                .containsExactly(
                        tuple("id", "path", true),
                        tuple("name", "path", true),
                        tuple("variant", "query", false),
                        tuple("JSON body", "body", true)
                );
    }

    @Test
    public void expandsBeanParametersIntoQueryParameters() throws Exception {
        final var result = jsonPath(createGenerator(UndocumentedParametersResource.class).generateForRoute("/undocumented", "http://localhost:12900/"));

        final List<Map<String, Object>> parameters = result.read("$.apis[?(@.path == '/undocumented')].operations[0].parameters[*]");
        assertThat(parameters).extracting(p -> p.get("name"), p -> p.get("paramType"), p -> p.get("defaultValue"))
                .containsExactly(
                        tuple("query", "query", null),
                        tuple("page", "query", "1"),
                        tuple("per_page", "query", "50"),
                        tuple("sort", "query", null),
                        tuple("order", "query", "asc")
                );
    }

    @Test
    public void describesSubtypesOfPolymorphicTypesThatOptIn() throws Exception {
        final var result = jsonPath(createGenerator(DrawingResource.class).generateForRoute("/drawings", "http://localhost:12900/"));

        assertThat(result.read("$.models.GeneratorTest__Drawing.properties.main[\"$ref\"]", String.class)).isEqualTo("GeneratorTest__Shape");
        assertThat(result.read("$.models.GeneratorTest__Shape.one_of[*][\"$ref\"]", List.class))
                .containsExactly("GeneratorTest__Circle", "GeneratorTest__Square");
        assertThat(result.read("$.models.GeneratorTest__Shape.discriminator.property_name", String.class)).isEqualTo("type");
        assertThat(result.read("$.models.GeneratorTest__Shape.discriminator.mapping", Map.class))
                .containsEntry("circle", "GeneratorTest__Circle")
                .containsEntry("square", "GeneratorTest__Square");
        assertThat(result.read("$.models.GeneratorTest__Circle.properties.radius.type", String.class)).isEqualTo("integer");
        assertThat(result.read("$.models.GeneratorTest__Square.properties.side.type", String.class)).isEqualTo("integer");
    }

    @Test
    public void describesSubtypesListedInJsonSubTypes() throws Exception {
        final var result = jsonPath(createGenerator(DrawingResource.class).generateForRoute("/drawings", "http://localhost:12900/"));

        assertThat(result.read("$.models.GeneratorTest__Fill.one_of[*][\"$ref\"]", List.class))
                .containsExactly("GeneratorTest__SolidFill", "GeneratorTest__PatternFill");
        assertThat(result.read("$.models.GeneratorTest__Fill.discriminator.property_name", String.class)).isEqualTo("kind");
        assertThat(result.read("$.models.GeneratorTest__Fill.discriminator.mapping", Map.class))
                .containsEntry("solid", "GeneratorTest__SolidFill")
                .containsEntry("pattern", "GeneratorTest__PatternFill");
    }

    @Test
    public void leavesTypesThatOptOutOfSubtypeUnionsUnchanged() throws Exception {
        final var result = jsonPath(createGenerator(DrawingResource.class).generateForRoute("/drawings", "http://localhost:12900/"));
        final Map<String, Object> stroke = result.read("$.models.GeneratorTest__Stroke");

        assertThat(stroke).doesNotContainKeys("one_of", "discriminator");
        assertThat(result.read("$.models.GeneratorTest__Stroke.properties.width.type", String.class)).isEqualTo("integer");
    }

    @Test
    public void leavesTypesWithoutSubtypesUnchanged() throws Exception {
        final var result = jsonPath(createGenerator(SampleResource.class).generateForRoute("/sample", "http://localhost:12900/"));
        final Map<String, Object> entity = result.read("$.models.GeneratorTest__SampleEntity");

        assertThat(entity).doesNotContainKeys("one_of", "discriminator");
    }

    private Generator createGenerator(Class<?> resource) {
        return new Generator(Collections.singleton(resource), objectMapper, false, true);
    }

    private ReadContext jsonPath(Map<String, Object> result) throws JsonProcessingException {
        return com.jayway.jsonpath.JsonPath.parse(objectMapper.writeValueAsString(result));
    }
}
