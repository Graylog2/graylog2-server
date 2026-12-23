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
package org.graylog2.rest;

import com.floreysoft.jmte.Engine;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class GraylogErrorPageGeneratorTest {
    @Test
    void escapesHtmlInAllFields() throws Exception {
        final GraylogErrorPageGenerator generator = new GraylogErrorPageGenerator(Engine.createEngine());

        final String page = generator.generate(null, 500, "<b>Reason</b>", "Can't \"describe\"",
                new IllegalStateException("<script>alert('x')</script> & more"));

        assertThat(page)
                .contains("<title>Graylog - &lt;b&gt;Reason&lt;/b&gt;</title>")
                // StringEscapeUtils#escapeHtml4 started escaping single quotes in commons-lang3 3.21.0, which is
                // equivalent for HTML text content
                .contains("<h1>Can&#39;t &quot;describe&quot;</h1>")
                .contains("<p>&lt;script&gt;alert(&#39;x&#39;)&lt;/script&gt; &amp; more</p>")
                .doesNotContain("<script>", "<b>");
    }

    @Test
    void usesDefaultsForMissingDescriptionAndException() throws Exception {
        final GraylogErrorPageGenerator generator = new GraylogErrorPageGenerator(Engine.createEngine());

        final String page = generator.generate(null, 500, "Internal Server Error", null, null);

        assertThat(page)
                .contains("<h1>Internal Server Error</h1>")
                .doesNotContain("<h2>Reason</h2>");
    }
}
