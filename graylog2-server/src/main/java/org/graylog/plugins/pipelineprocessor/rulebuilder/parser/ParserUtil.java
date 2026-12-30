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

public class ParserUtil {

    private static final Pattern IDENTIFIER = Pattern.compile("[a-zA-Z_][a-zA-Z_0-9]*");
    private static final String HEX_DIGITS = "0123456789abcdefABCDEF";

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
                syntax += variableReference(valueString);
            } else {
                syntax += "\"" + StringEscapeUtils.escapeJava(valueString) + "\""; // value set as string
            }
        } else {
            syntax += scalar(value);
        }
        return syntax;
    }

    static final String generateForFragment(RuleBuilderStep step, Configuration configuration) {
        final String fragmentName = step.function();
        Map<String, Object> filteredParams = new HashMap<>();
        if (step.parameters() != null) {
            for (Map.Entry<String, Object> val : step.parameters().entrySet()) {
                if (val.getValue() instanceof String s) {
                    if (StringUtils.isBlank(s)) {
                        continue;
                    }
                    filteredParams.put(val.getKey(), s.startsWith("$") ? variableReference(s) : stringLiteral(s));
                } else if (val.getValue() != null) {
                    filteredParams.put(val.getKey(), scalar(val.getValue()));
                }
            }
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

    static String validateOutputVariable(String name) {
        if (name != null && !IDENTIFIER.matcher(name).matches()) {
            throw new IllegalArgumentException(f("Invalid output variable name: %s", name));
        }
        return name;
    }

    static String variableReference(String value) {
        final String name = value.substring(1);
        if (!IDENTIFIER.matcher(name).matches()) {
            throw new IllegalArgumentException(f("Invalid variable reference: %s", value));
        }
        return name;
    }

    static Object scalar(Object value) {
        if (value instanceof Number || value instanceof Boolean) {
            return value;
        }
        throw new IllegalArgumentException(f("Unsupported parameter value type: %s", value.getClass().getSimpleName()));
    }

    // The rule parser does not unescape rule names, so the title must already be a valid literal body.
    static String validateRuleTitle(String title) {
        if (!stringLiteral(title).equals("\"" + title + "\"")) {
            throw new IllegalArgumentException("Rule title must not contain unescaped double quotes or backslashes");
        }
        return title;
    }

    // Keeps valid escape sequences as they are, so existing rule builder rules generate unchanged source.
    // Mixing them with stray backslashes is ambiguous (\b in "\b\d+" would become a backspace), so it is rejected.
    static String stringLiteral(String value) {
        final StringBuilder sb = new StringBuilder(value.length() + 2).append('"');
        boolean hasEscapeSequence = false;
        boolean hasStrayBackslash = false;
        int i = 0;
        while (i < value.length()) {
            final char c = value.charAt(i);
            if (c == '"') {
                sb.append("\\\"");
                i++;
            } else if (c == '\\') {
                final int len = escapeSequenceLength(value, i);
                if (len > 0) {
                    hasEscapeSequence = true;
                    sb.append(value, i, i + len);
                    i += len;
                } else {
                    hasStrayBackslash = true;
                    sb.append("\\\\");
                    i++;
                }
            } else {
                sb.append(c);
                i++;
            }
        }
        if (hasEscapeSequence && hasStrayBackslash) {
            throw new IllegalArgumentException(f("Ambiguous backslashes, write each literal backslash as \\\\: %s", value));
        }
        return sb.append('"').toString();
    }

    private static int escapeSequenceLength(String s, int start) {
        if (start + 1 >= s.length()) {
            return 0;
        }
        final char next = s.charAt(start + 1);
        if ("btnfr\"'\\".indexOf(next) >= 0) {
            return 2;
        }
        if (next == 'u') {
            if (start + 6 > s.length()) {
                return 0;
            }
            for (int j = start + 2; j < start + 6; j++) {
                if (HEX_DIGITS.indexOf(s.charAt(j)) < 0) {
                    return 0;
                }
            }
            return 6;
        }
        if (next >= '0' && next <= '7') {
            int end = start + 2;
            final int max = next <= '3' ? start + 4 : start + 3;
            while (end < Math.min(max, s.length()) && s.charAt(end) >= '0' && s.charAt(end) <= '7') {
                end++;
            }
            return end - start;
        }
        return 0;
    }
}
