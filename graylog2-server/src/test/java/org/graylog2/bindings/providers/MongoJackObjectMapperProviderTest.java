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
package org.graylog2.bindings.providers;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.OptBoolean;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mongodb.MongoClientSettings;
import com.mongodb.client.model.Filters;
import jakarta.annotation.Nullable;
import org.bson.BsonDateTime;
import org.bson.BsonDecimal128;
import org.bson.BsonDocument;
import org.bson.BsonDocumentReader;
import org.bson.BsonDocumentWriter;
import org.bson.BsonString;
import org.bson.BsonValue;
import org.bson.codecs.Codec;
import org.bson.codecs.DecoderContext;
import org.bson.codecs.EncoderContext;
import org.bson.types.Decimal128;
import org.graylog2.database.jackson.CustomJacksonCodecRegistry;
import org.graylog2.shared.bindings.providers.ObjectMapperProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

class MongoJackObjectMapperProviderTest {
    private static final Instant INSTANT = Instant.parse("2024-06-15T10:30:00.123Z");

    private final CustomJacksonCodecRegistry codecRegistry = new CustomJacksonCodecRegistry(
            new MongoJackObjectMapperProvider(new ObjectMapperProvider().get()).get(),
            MongoClientSettings.getDefaultCodecRegistry());
    private final Codec<InstantDTO> codec = codecRegistry.get(InstantDTO.class);
    private final ObjectMapper restObjectMapper = new ObjectMapperProvider().get();

    @Test
    void writesInstantAsBsonDate() {
        final BsonDocument document = encode(new InstantDTO(INSTANT, Optional.of(INSTANT)));

        assertThat(document.get("timestamp")).isEqualTo(new BsonDateTime(INSTANT.toEpochMilli()));
        assertThat(document.get("optional_timestamp")).isEqualTo(new BsonDateTime(INSTANT.toEpochMilli()));
    }

    @Test
    void truncatesInstantToMilliseconds() {
        final Instant instant = Instant.parse("2024-06-15T10:30:00.123456789Z");

        final InstantDTO result = decode(encode(new InstantDTO(instant, Optional.empty())));

        assertThat(result.timestamp()).isEqualTo(Instant.parse("2024-06-15T10:30:00.123Z"));
    }

    @Test
    void readsBsonDate() {
        final BsonDocument document = new BsonDocument()
                .append("timestamp", new BsonDateTime(INSTANT.toEpochMilli()))
                .append("optional_timestamp", new BsonDateTime(INSTANT.toEpochMilli()));

        final InstantDTO result = decode(document);

        assertThat(result.timestamp()).isEqualTo(INSTANT);
        assertThat(result.optionalTimestamp()).contains(INSTANT);
    }

    @Test
    void readsLegacyIsoString() {
        // Instants were stored as ISO-8601 strings before they were written as BSON dates.
        // MongoInstantDeserializer reads them through Jackson's InstantDeserializer.
        final BsonDocument document = new BsonDocument()
                .append("timestamp", new BsonString("2024-06-15T10:30:00.123456789Z"))
                .append("optional_timestamp", new BsonString("2024-06-15T10:30:00Z"));

        final InstantDTO result = decode(document);

        assertThat(result.timestamp()).isEqualTo(Instant.parse("2024-06-15T10:30:00.123456789Z"));
        assertThat(result.optionalTimestamp()).contains(Instant.parse("2024-06-15T10:30:00Z"));
    }

    @Test
    void writesInstantFilterValueAsBsonDate() {
        final BsonDocument filter = Filters.gte("timestamp", INSTANT).toBsonDocument(BsonDocument.class, codecRegistry);

        assertThat(filter.getDocument("timestamp").get("$gte")).isEqualTo(new BsonDateTime(INSTANT.toEpochMilli()));
    }

    @ParameterizedTest
    @ValueSource(strings = {"2024-06-15T10:30:00Z", "2024-06-15T10:30:00.120Z", "2024-06-15T10:30:00.123456789Z"})
    void writesStringFormatAsIsoString(String value) {
        final Instant instant = Instant.parse(value);
        // Before Instants were written as BSON dates, the MongoDB mapper used the default JavaTimeModule
        // serializer, which is still what the REST mapper uses.
        final String previouslyStored = restObjectMapper.convertValue(instant, String.class);

        final BsonDocument document = encode(StringFormatDTO.class, new StringFormatDTO(instant, Optional.of(instant)));

        assertThat(document.get("timestamp")).isEqualTo(new BsonString(previouslyStored));
        assertThat(document.get("optional_timestamp")).isEqualTo(new BsonString(previouslyStored));
        assertThat(decode(StringFormatDTO.class, document))
                .isEqualTo(new StringFormatDTO(instant, Optional.of(instant)));
    }

    @Test
    void stringFormatFilterValueMatchesStoredValue() {
        final Instant instant = Instant.parse("2024-06-15T10:30:00.120Z");

        // Raw filter values bypass field annotations, so they must be converted explicitly.
        final BsonDocument filter = Filters.gte("timestamp", instant.toString())
                .toBsonDocument(BsonDocument.class, codecRegistry);

        final BsonDocument document = encode(StringFormatDTO.class, new StringFormatDTO(instant, Optional.empty()));
        assertThat(filter.getDocument("timestamp").get("$gte")).isEqualTo(document.get("timestamp"));
    }

    @Test
    void writesNumberFormatAsDecimal() {
        final Instant instant = Instant.parse("2024-06-15T10:30:00.123456789Z");

        final BsonDocument document = encode(NumberFormatDTO.class, new NumberFormatDTO(instant));

        assertThat(document.get("timestamp"))
                .isEqualTo(new BsonDecimal128(new Decimal128(new BigDecimal("1718447400.123456789"))));
        assertThat(decode(NumberFormatDTO.class, document)).isEqualTo(new NumberFormatDTO(instant));
    }

    @Test
    void writesPatternFormatAsFormattedString() {
        final BsonDocument document = encode(PatternFormatDTO.class, new PatternFormatDTO(INSTANT));

        assertThat(document.get("timestamp")).isEqualTo(new BsonString("2024-06-15 10:30:00.123"));
        assertThat(decode(PatternFormatDTO.class, document)).isEqualTo(new PatternFormatDTO(INSTANT));
    }

    @Test
    void writesBsonDateForFormatsWithoutExplicitShapeOrPattern() {
        final BsonDateTime date = new BsonDateTime(INSTANT.toEpochMilli());
        final NoExplicitFormatDTO value = new NoExplicitFormatDTO(INSTANT, INSTANT, INSTANT, INSTANT);
        final BsonDocument document = encode(NoExplicitFormatDTO.class, value);

        assertThat(document).isEqualTo(new BsonDocument()
                .append("timezone_only", date)
                .append("feature_only", date)
                .append("natural", date)
                .append("any", date));
        assertThat(decode(NoExplicitFormatDTO.class, document)).isEqualTo(value);
    }

    @Test
    void readsBsonDateForFormatsThatReplaceJacksonDeserializer() {
        // Jackson replaces its Instant deserializer with a field-specific copy for these formats.
        final DeserializerReplacingFormatDTO value = new DeserializerReplacingFormatDTO(INSTANT, INSTANT, INSTANT);
        final BsonDocument document = encode(DeserializerReplacingFormatDTO.class, value);

        assertThat(document.values()).allMatch(BsonValue::isDateTime);
        assertThat(decode(DeserializerReplacingFormatDTO.class, document)).isEqualTo(value);
    }

    private BsonDocument encode(InstantDTO value) {
        final BsonDocument document = new BsonDocument();
        codec.encode(new BsonDocumentWriter(document), value, EncoderContext.builder().build());
        return document;
    }

    private InstantDTO decode(BsonDocument document) {
        return codec.decode(new BsonDocumentReader(document), DecoderContext.builder().build());
    }

    private <T> BsonDocument encode(Class<T> type, T value) {
        final BsonDocument document = new BsonDocument();
        codecRegistry.get(type).encode(new BsonDocumentWriter(document), value, EncoderContext.builder().build());
        return document;
    }

    private <T> T decode(Class<T> type, BsonDocument document) {
        return codecRegistry.get(type).decode(new BsonDocumentReader(document), DecoderContext.builder().build());
    }

    record InstantDTO(@Nullable @JsonProperty("timestamp") Instant timestamp,
                      @JsonProperty("optional_timestamp") Optional<Instant> optionalTimestamp) {
    }

    record StringFormatDTO(@JsonFormat(shape = JsonFormat.Shape.STRING) @JsonProperty("timestamp") Instant timestamp,
                           @JsonFormat(shape = JsonFormat.Shape.STRING) @JsonProperty("optional_timestamp")
                           Optional<Instant> optionalTimestamp) {
    }

    record NumberFormatDTO(@JsonFormat(shape = JsonFormat.Shape.NUMBER) @JsonProperty("timestamp") Instant timestamp) {
    }

    record PatternFormatDTO(@JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss.SSS", timezone = "UTC")
                            @JsonProperty("timestamp") Instant timestamp) {
    }

    record NoExplicitFormatDTO(@JsonFormat(timezone = "Europe/Berlin")
                               @JsonProperty("timezone_only") Instant timezoneOnly,
                               @JsonFormat(with = JsonFormat.Feature.ACCEPT_SINGLE_VALUE_AS_ARRAY)
                               @JsonProperty("feature_only") Instant featureOnly,
                               @JsonFormat(shape = JsonFormat.Shape.NATURAL) @JsonProperty("natural") Instant natural,
                               @JsonFormat(shape = JsonFormat.Shape.ANY) @JsonProperty("any") Instant any) {
    }

    record DeserializerReplacingFormatDTO(@JsonFormat(lenient = OptBoolean.FALSE)
                                          @JsonProperty("lenient") Instant lenient,
                                          @JsonFormat(with = JsonFormat.Feature.ADJUST_DATES_TO_CONTEXT_TIME_ZONE)
                                          @JsonProperty("adjust_time_zone") Instant adjustTimeZone,
                                          @JsonFormat(without = JsonFormat.Feature.READ_DATE_TIMESTAMPS_AS_NANOSECONDS)
                                          @JsonProperty("read_nanoseconds") Instant readNanoseconds) {
    }
}
