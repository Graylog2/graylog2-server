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
package org.graylog.plugins.pipelineprocessor.rulebuilder.parser;

import freemarker.template.Configuration;
import freemarker.template.Template;
import freemarker.template.TemplateNotFoundException;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.text.StringEscapeUtils;
import org.graylog.plugins.pipelineprocessor.ast.functions.FunctionDescriptor;
import org.graylog.plugins.pipelineprocessor.ast.functions.ParameterDescriptor;
import org.graylog.plugins.pipelineprocessor.rulebuilder.RuleBuilderStep;

import java.io.StringWriter;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import static org.graylog2.shared.utilities.StringUtils.f;

/**
 * Rule builder steps are converted to rule source by string concatenation. Every value that does not come from a fixed
 * template must be checked, otherwise a value can end the surrounding expression and add rule code that the rule
 * builder does not offer.
 */
public class ParserUtil {

    // Plain identifiers of the rule language grammar. Backtick-quoted identifiers are not accepted.
    private static final Pattern IDENTIFIER = Pattern.compile("[a-zA-Z_][a-zA-Z0-9_]*");

    // Text between the double quotes of a string literal. See "String" and "EscapeSequence" in RuleLang.g4.
    private static final Pattern STRING_LITERAL_CONTENT =
            Pattern.compile("(?:[^\"\\\\]|\\\\(?:[btnfr\"'\\\\0-7]|u[0-9a-fA-F]{4}))*+");

    static String requireIdentifier(String value, String description) {
        if (value == null || !IDENTIFIER.matcher(value).matches()) {
            throw new IllegalArgumentException(f("Invalid %s <%s>: must start with a letter or underscore and contain only letters, digits and underscores",
                    description, value));
        }
        return value;
    }

    /**
     * Output variables are optional, but if there is one, it must be an identifier.
     */
    static void checkOutputVariable(RuleBuilderStep step) {
        if (StringUtils.isNotEmpty(step.outputvariable())) {
            requireIdentifier(step.outputvariable(), "output variable");
        }
    }

    /**
     * For values that are put between double quotes without escaping them. Accepts only values that form exactly one
     * string literal.
     */
    static String requireStringLiteralContent(String value, String description) {
        if (!STRING_LITERAL_CONTENT.matcher(value).matches()) {
            throw new IllegalArgumentException(f("Invalid %s: unescaped double quote or invalid escape sequence", description));
        }
        return value;
    }

    private static Object requireScalar(String parameterName, Object value) {
        if (value instanceof Number || value instanceof Boolean) {
            return value;
        }
        throw new IllegalArgumentException(f("Unsupported value type %s for parameter <%s>",
                value.getClass().getSimpleName(), parameterName));
    }

    static final String generateForFunction(RuleBuilderStep step, FunctionDescriptor<?> function) {
        return generateForFunction(step, function, 1);
    }

    static final String generateForFunction(RuleBuilderStep step, FunctionDescriptor<?> function, int level) {
        String syntax = function.name() + "(";
        String params = function.params().stream()
                .map(p -> addFunctionParameter(p, step))
                .filter(Objects::nonNull)
                .collect(Collectors.joining("," + ConditionParser.NL));
        if (StringUtils.isEmpty(params)) {
            return syntax + ")";
        } else {
            return syntax + ConditionParser.NL + params + ConditionParser.NL + StringUtils.repeat("  ", level) + ")";
        }
    }

    static final String addFunctionParameter(ParameterDescriptor descriptor, RuleBuilderStep step) {
        final String parameterName = descriptor.name(); // parameter name needed by function
        final Map<String, Object> parameters = step.parameters();
        if (Objects.isNull(parameters)) {
            return null;
        }
        final Object value = parameters.get(parameterName); // parameter value set by rule definition
        String syntax = "    " + parameterName + " : ";
        if (value == null) {
            return null;
        } else if (value instanceof String valueString) {
            if (StringUtils.isEmpty(valueString)) {
                return null;
            } else if (valueString.startsWith("$")) { // value set as variable
                syntax += requireIdentifier(valueString.substring(1), "variable reference for parameter " + parameterName);
            } else {
                syntax += "\"" + StringEscapeUtils.escapeJava(valueString) + "\""; // value set as string
            }
        } else {
            syntax += requireScalar(parameterName, value);
        }
        return syntax;
    }

    static final String generateForFragment(RuleBuilderStep step, Configuration configuration) {
        final String fragmentName = step.function();
        final Map<String, Object> filteredParams = new HashMap<>();
        if (step.parameters() != null) {
            step.parameters().forEach((name, value) -> {
                final boolean isBlank = value == null || (value instanceof String s && StringUtils.isBlank(s));
                if (!isBlank) {
                    filteredParams.put(name, toFragmentParameter(name, value));
                }
            });
        }
        try {
            Template template = configuration.getTemplate(fragmentName);
            StringWriter writer = new StringWriter();
            template.process(filteredParams, writer);
            writer.close();
            return writer.toString();
        } catch (TemplateNotFoundException e) {
            throw new IllegalArgumentException(f("No template found for fragment %s", fragmentName));
        } catch (Exception e) {
            throw new IllegalArgumentException("Error converting fragment template to fragment.", e);
        }

    }

    private static Object toFragmentParameter(String name, Object value) {
        if (!(value instanceof String s)) {
            return requireScalar(name, value);
        }
        if (s.startsWith("$")) { // value set as variable
            return requireIdentifier(s.substring(1), "variable reference for parameter " + name);
        }
        // Not escaped, because that would change the meaning of existing values that already contain escape sequences.
        return "\"" + requireStringLiteralContent(s, "value for parameter " + name) + "\"";
    }

}
