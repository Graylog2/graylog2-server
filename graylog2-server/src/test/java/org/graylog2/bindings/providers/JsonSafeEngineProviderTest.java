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

import com.floreysoft.jmte.Engine;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class JsonSafeEngineProviderTest {
    private final Engine engine = new JsonSafeEngineProvider().get();

    private String render(Object value) {
        return engine.transform("${value}", Map.of("value", value));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', quoteCharacter = '`', value = {
            "plain text           | plain text",
            "http://example.org/a | http:\\/\\/example.org\\/a",
            "say \"hi\"           | say \\\"hi\\\"",
            "back\\slash          | back\\\\slash",
            "it's                 | it's",
            "<b>&</b>             | <b>&<\\/b>",
    })
    void escapesStringsForJson(String input, String expected) {
        assertThat(render(input)).isEqualTo(expected);
    }

    @Test
    void escapesControlAndNonAsciiCharacters() {
        assertThat(render("line\nbreak\ttab\r\u0001")).isEqualTo("line\\nbreak\\ttab\\r\\u0001");
        // DEL is valid unescaped in JSON, escaping it is equivalent
        assertThat(render("\u007f")).isEqualTo("\\u007F");
        assertThat(render("zażółć €")).isEqualTo("za\\u017C\\u00F3\\u0142\\u0107 \\u20AC");
        assertThat(render("😀")).isEqualTo("\\uD83D\\uDE00");
    }

    @Test
    void escapesSingleValueMapsAndCollections() {
        assertThat(render(Map.of("key", "a/\"b\""))).isEqualTo("a\\/\\\"b\\\"");
        assertThat(render(List.of("a/\"b\""))).isEqualTo("a\\/\\\"b\\\"");
    }
}
