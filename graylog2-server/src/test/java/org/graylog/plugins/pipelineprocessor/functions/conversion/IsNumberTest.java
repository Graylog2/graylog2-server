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
package org.graylog.plugins.pipelineprocessor.functions.conversion;

import org.antlr.v4.runtime.CommonToken;
import org.graylog.plugins.pipelineprocessor.EvaluationContext;
import org.graylog.plugins.pipelineprocessor.ast.expressions.BooleanExpression;
import org.graylog.plugins.pipelineprocessor.ast.expressions.Expression;
import org.graylog.plugins.pipelineprocessor.ast.expressions.StringExpression;
import org.graylog.plugins.pipelineprocessor.ast.functions.FunctionArgs;
import org.graylog2.plugin.TestMessageFactory;
import org.joda.time.DateTime;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.Duration;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

class IsNumberTest {
    private final IsNumber function = new IsNumber();
    private final EvaluationContext context = new EvaluationContext(
            new TestMessageFactory().createMessage("__dummy", "__dummy", DateTime.parse("2010-07-30T16:03:25Z")));

    private boolean isNumber(String value) {
        final Map<String, Expression> args = Map.of(
                "value", new StringExpression(new CommonToken(0), value),
                "attemptConversion", new BooleanExpression(new CommonToken(0), true));
        return function.evaluate(new FunctionArgs(function, args), context);
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "23", "-23", "23.42", "-23.42", ".5", "-.5", "0.5"})
    void convertsNumberStrings(String value) {
        assertThat(isNumber(value)).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "-", ".", "-.", "1.", "--1", "+1", "1.2.3", "1-2", " 1", "1 ", "NaN", "Infinity",
            "1e5", "1.5d", "2F", "0x1F", "\u0663", "\uFF11", "\uD835\uDFD9"})
    void rejectsOtherStrings(String value) {
        assertThat(isNumber(value)).isFalse();
    }

    @Test
    void handlesLongValuesInLinearTime() {
        // Guards against implementations like the regex "-?[0-9]*\\.?[0-9]+", which takes many seconds to reject
        // long digit strings because of backtracking.
        final String digits = "1".repeat(200_000);

        assertTimeoutPreemptively(Duration.ofSeconds(2), () -> {
            assertThat(isNumber(digits + "x")).isFalse();
            assertThat(isNumber(digits + "." + digits)).isTrue();
            assertThat(isNumber(digits + "." + digits + ".")).isFalse();
        });
    }
}
