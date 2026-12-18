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
import org.graylog.plugins.pipelineprocessor.ast.expressions.LongExpression;
import org.graylog.plugins.pipelineprocessor.ast.expressions.StringExpression;
import org.graylog.plugins.pipelineprocessor.ast.functions.FunctionArgs;
import org.graylog2.plugin.TestMessageFactory;
import org.joda.time.DateTime;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class IsBooleanTest {
    private final IsBoolean function = new IsBoolean();
    private final EvaluationContext context = new EvaluationContext(
            new TestMessageFactory().createMessage("__dummy", "__dummy", DateTime.parse("2010-07-30T16:03:25Z")));

    private boolean isBool(Expression value, boolean attemptConversion) {
        final Map<String, Expression> args = Map.of(
                "value", value,
                "attemptConversion", new BooleanExpression(new CommonToken(0), attemptConversion));
        return function.evaluate(new FunctionArgs(function, args), context);
    }

    private static StringExpression string(String value) {
        return new StringExpression(new CommonToken(0), value);
    }

    @Test
    void withoutConversionOnlyBooleansMatch() {
        assertThat(isBool(new BooleanExpression(new CommonToken(0), true), false)).isTrue();
        assertThat(isBool(string("true"), false)).isFalse();
    }

    @ParameterizedTest
    @ValueSource(strings = {"true", "FALSE", "tRuE", "yes", "No", "on", "OFF", "y", "N", "t", "F"})
    void convertsBooleanStrings(String value) {
        assertThat(isBool(string(value), true)).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {"1", "0", "", " true", "truee", "falses", "maybe", "null"})
    void rejectsOtherStrings(String value) {
        assertThat(isBool(string(value), true)).isFalse();
    }

    @Test
    void rejectsNumbers() {
        assertThat(isBool(new LongExpression(new CommonToken(0), 1), true)).isFalse();
    }
}
