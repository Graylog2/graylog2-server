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
package org.graylog2.inputs;

import org.graylog2.plugin.inputs.MessageInput;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class InputConfigDefaultsTest {
    private final MessageInput.Config inputConfig = mock(MessageInput.Config.class);

    @Test
    void appliesNewInputDefaults() {
        when(inputConfig.withNewInputDefaults(any())).thenReturn(Map.of("setting", 1, "added", "new-default"));

        assertThat(InputConfigDefaults.withNewInputDefaults(inputConfig, "type", Map.of("setting", 1)))
                .containsOnly(Map.entry("setting", 1), Map.entry("added", "new-default"));
    }

    @Test
    void failsWithInputTypeIfNewInputDefaultsFail() {
        final IllegalArgumentException cause = new IllegalArgumentException("broken");
        when(inputConfig.withNewInputDefaults(any())).thenThrow(cause);

        assertThatThrownBy(() -> InputConfigDefaults.withNewInputDefaults(inputConfig, "the-type", Map.of()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("the-type")
                .hasCause(cause);
    }

    @Test
    void failsWithInputTypeIfNewInputDefaultsReturnNull() {
        when(inputConfig.withNewInputDefaults(any())).thenReturn(null);

        assertThatThrownBy(() -> InputConfigDefaults.withNewInputDefaults(inputConfig, "the-type", Map.of()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("the-type");
    }

    @Test
    void returnsGivenConfigurationIfUnchanged() {
        final Map<String, Object> configuration = Map.of("setting", 1);
        when(inputConfig.withStoredInputDefaults(any())).thenAnswer(invocation -> invocation.getArgument(0));

        assertThat(InputConfigDefaults.withStoredInputDefaults(inputConfig, "id", "type", configuration))
                .isSameAs(configuration);
    }

    @Test
    void returnsMutableCopyWithDefaults() {
        when(inputConfig.withStoredInputDefaults(any())).thenReturn(Map.of("setting", 1, "added", "stored-default"));

        final Map<String, Object> result = InputConfigDefaults.withStoredInputDefaults(
                inputConfig, "id", "type", Map.of("setting", 1));

        assertThat(result).containsOnly(Map.entry("setting", 1), Map.entry("added", "stored-default"));
        result.put("other", 2);
        assertThat(result).containsEntry("other", 2);
    }

    @Test
    void returnsGivenConfigurationIfInputTypeFails() {
        final Map<String, Object> configuration = Map.of("setting", 1);
        when(inputConfig.withStoredInputDefaults(any())).thenThrow(new IllegalStateException("broken"));

        assertThat(InputConfigDefaults.withStoredInputDefaults(inputConfig, "id", "type", configuration))
                .isSameAs(configuration);
    }

    @Test
    void returnsGivenConfigurationIfInputTypeReturnsNull() {
        final Map<String, Object> configuration = Map.of("setting", 1);
        when(inputConfig.withStoredInputDefaults(any())).thenReturn(null);

        assertThat(InputConfigDefaults.withStoredInputDefaults(inputConfig, "id", "type", configuration))
                .isSameAs(configuration);
    }
}
