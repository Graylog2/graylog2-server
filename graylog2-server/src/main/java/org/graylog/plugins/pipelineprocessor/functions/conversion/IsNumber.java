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

import org.graylog.plugins.pipelineprocessor.EvaluationContext;
import org.graylog.plugins.pipelineprocessor.ast.functions.AbstractFunction;
import org.graylog.plugins.pipelineprocessor.ast.functions.FunctionArgs;
import org.graylog.plugins.pipelineprocessor.ast.functions.FunctionDescriptor;
import org.graylog.plugins.pipelineprocessor.ast.functions.ParameterDescriptor;
import org.graylog.plugins.pipelineprocessor.rulebuilder.RuleBuilderFunctionGroup;

import static org.graylog.plugins.pipelineprocessor.ast.functions.ParameterDescriptor.bool;
import static org.graylog.plugins.pipelineprocessor.ast.functions.ParameterDescriptor.object;

public class IsNumber extends AbstractFunction<Boolean> {
    public static final String NAME = "is_number";

    private final ParameterDescriptor<Object, Object> valueParam;
    private final ParameterDescriptor<Boolean, Boolean> conversionParam;

    public IsNumber() {
        valueParam = object("value").ruleBuilderVariable().description("Value to check").build();
        conversionParam = bool("attemptConversion").optional().description("Try to convert value to a number from its string representation (default: false)").build();
    }

    @Override
    public Boolean evaluate(FunctionArgs args, EvaluationContext context) {
        final Object value = valueParam.required(args, context);
        final boolean convert = conversionParam.optional(args, context).orElse(false);
        if (value instanceof Number) {
            return true;
        }
        if (convert) {
            return isParsableNumber(String.valueOf(value));
        }
        return false;
    }

    // An optional leading minus sign followed by ASCII digits with at most one decimal point. Matches the semantics of
    // commons-lang3 NumberUtils#isParsable up to 3.20.0, except for non-ASCII digits. Newer versions also accept
    // values like "NaN", "1e5", "1.5d", "+1" or whitespace-padded numbers.
    private static boolean isParsableNumber(String value) {
        final int start = value.startsWith("-") ? 1 : 0;
        if (value.length() == start || value.endsWith(".")) {
            return false;
        }
        boolean decimalPoint = false;
        for (int i = start; i < value.length(); i++) {
            final char ch = value.charAt(i);
            if (ch == '.' && !decimalPoint) {
                decimalPoint = true;
            } else if (ch < '0' || ch > '9') {
                return false;
            }
        }
        return true;
    }

    @Override
    public FunctionDescriptor<Boolean> descriptor() {
        return FunctionDescriptor.<Boolean>builder()
                .name(NAME)
                .returnType(Boolean.class)
                .params(valueParam, conversionParam)
                .description("Checks whether a value is a number")
                .ruleBuilderEnabled(false)
                .ruleBuilderName("Check if number")
                .ruleBuilderTitle("Check if '${value}' is a number")
                .ruleBuilderFunctionGroup(RuleBuilderFunctionGroup.BOOLEAN)
                .build();
    }
}
