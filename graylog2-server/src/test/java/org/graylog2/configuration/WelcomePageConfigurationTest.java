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
package org.graylog2.configuration;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.graylog2.shared.bindings.providers.ObjectMapperProvider;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class WelcomePageConfigurationTest {
    private final ObjectMapper objectMapper = new ObjectMapperProvider().get();

    @Test
    void deserializesConfigurationStoredWithoutEmptyStates() throws Exception {
        final var config = objectMapper.readValue("{\"disable_metrics\":true}", WelcomePageConfiguration.class);

        assertThat(config.disableMetrics()).isTrue();
        assertThat(config.emptyStates()).isEmpty();
    }

    @Test
    void roundTripsEmptyStates() throws Exception {
        final var config = new WelcomePageConfiguration(false, Map.of("Messages Today", "**Nothing** yet"));

        final var json = objectMapper.writeValueAsString(config);

        assertThat(json).contains("\"empty_states\"");
        assertThat(objectMapper.readValue(json, WelcomePageConfiguration.class)).isEqualTo(config);
    }

    @Test
    void defaultHasNoEmptyStates() {
        assertThat(WelcomePageConfiguration.DEFAULT.emptyStates()).isEmpty();
    }
}
