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
package org.graylog.plugins.pipelineprocessor.parser;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PipelineRuleParserUnescapeTest {
    @Test
    void unescapesValidEscapes() {
        assertThat(PipelineRuleParser.unescape("a\\tb\\nc")).isEqualTo("a\tb\nc");
        assertThat(PipelineRuleParser.unescape("\\u0041\\uu0042\\u+0043")).isEqualTo("ABC");
        assertThat(PipelineRuleParser.unescape("\\\\u12")).isEqualTo("\\u12");
        assertThat(PipelineRuleParser.unescape("\\\\\\u0041")).isEqualTo("\\A");
    }

    @Test
    void rejectsTruncatedUnicodeEscape() {
        assertThatThrownBy(() -> PipelineRuleParser.unescape("\\u12"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Less than 4 hex digits");
        assertThatThrownBy(() -> PipelineRuleParser.unescape("abc\\u"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsNonHexUnicodeEscape() {
        assertThatThrownBy(() -> PipelineRuleParser.unescape("\\uZZZZ"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Unable to parse unicode value");
        assertThatThrownBy(() -> PipelineRuleParser.unescape("\\u-123"))
                .isInstanceOf(IllegalArgumentException.class);
        // Fullwidth digits are digits for Character#digit, but StringEscapeUtils#unescapeJava doesn't decode them
        assertThatThrownBy(() -> PipelineRuleParser.unescape("\\u\uFF11\uFF12\uFF13\uFF14"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Unable to parse unicode value");
    }
}
