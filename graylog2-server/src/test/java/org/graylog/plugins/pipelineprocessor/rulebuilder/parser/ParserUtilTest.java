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

import com.google.common.collect.ImmutableList;
import freemarker.cache.StringTemplateLoader;
import freemarker.template.Configuration;
import org.graylog.plugins.pipelineprocessor.ast.functions.FunctionDescriptor;
import org.graylog.plugins.pipelineprocessor.ast.functions.ParameterDescriptor;
import org.graylog.plugins.pipelineprocessor.rulebuilder.RuleBuilderStep;
import org.graylog2.bindings.providers.SecureFreemarkerConfigProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.graylog.plugins.pipelineprocessor.ast.functions.ParameterDescriptor.integer;
import static org.graylog.plugins.pipelineprocessor.ast.functions.ParameterDescriptor.string;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

public class ParserUtilTest {


    private static final String NL = System.lineSeparator();

    Configuration configuration;

    @BeforeEach
    public void initializeFreemarkerConfig() {
        SecureFreemarkerConfigProvider secureFreemarkerConfigProvider = new SecureFreemarkerConfigProvider();
        this.configuration = secureFreemarkerConfigProvider.get();
        configuration.setNumberFormat("computer");
        configuration.setLogTemplateExceptions(false);
        StringTemplateLoader templateLoader = new StringTemplateLoader();
        templateLoader.putTemplate("test_fragment1", "let gl2_fragmentvar_v1 = $message.${field};");
        templateLoader.putTemplate("test_fragment2", "let gl2_fragmentvar_v1 = $message.${field!\"defaultField\"};");
        templateLoader.putTemplate("test_numeric_fragment", "( has_field(${field}) && to_long($message.${field}) <= ${fieldValue} )");
        configuration.setTemplateLoader(templateLoader);
    }

    @Test
    public void generateFunctionWithNoParamGeneration() {
        RuleBuilderStep step = RuleBuilderStep.builder().function("function1").build();
        final FunctionDescriptor<Boolean> descriptor = FunctionUtil.testFunction(
                "function1", ImmutableList.of(
                        string("required").build(),
                        integer("optional").optional().build()
                ), Boolean.class
        ).descriptor();
        assertThat(ParserUtil.generateForFunction(step, descriptor)).isEqualTo(
                "function1()"
        );
    }

    @Test
    public void generateFunctionWithSingleParamGeneration() {
        RuleBuilderStep step = RuleBuilderStep.builder().function("function1")
                .parameters(Map.of("required", "val1")).build();
        final FunctionDescriptor<Boolean> descriptor = FunctionUtil.testFunction(
                "function1", ImmutableList.of(
                        string("required").build(),
                        integer("optional").optional().build()
                ), Boolean.class
        ).descriptor();
        assertThat(ParserUtil.generateForFunction(step, descriptor)).isEqualTo(
                "function1(" + NL + "    required : \"val1\"" + NL + "  )"
        );
    }

    @Test
    public void generateFunctionWithMultipleParamsGeneration() {
        RuleBuilderStep step = RuleBuilderStep.builder().function("function1")
                .parameters(Map.of("required", "val1", "optional", 1)).build();
        final FunctionDescriptor<Boolean> descriptor = FunctionUtil.testFunction(
                "function1", ImmutableList.of(
                        string("required").build(),
                        integer("optional").optional().build()
                ), Boolean.class
        ).descriptor();
        assertThat(ParserUtil.generateForFunction(step, descriptor)).isEqualTo(
                "function1(" + NL +
                        "    required : \"val1\"," + NL +
                        "    optional : 1" + NL +
                        "  )"
        );
    }


    @Test
    public void addFunctionParameterNull_WhenNoParametersAreSet() {
        RuleBuilderStep step = mock(RuleBuilderStep.class);
        when(step.parameters()).thenReturn(null);
        ParameterDescriptor descriptor = mock(ParameterDescriptor.class);
        assertThat(ParserUtil.addFunctionParameter(descriptor, step)).isNull();
    }

    @Test
    public void addFunctionParameterNull_WhenNoParameterValueIsSet() {
        RuleBuilderStep step = mock(RuleBuilderStep.class);
        Map<String, Object> params = new HashMap<>();
        when(step.parameters()).thenReturn(params);
        ParameterDescriptor descriptor = mock(ParameterDescriptor.class);
        when(descriptor.optional()).thenReturn(true);
        assertThat(ParserUtil.addFunctionParameter(descriptor, step)).isNull();
    }

    @Test
    public void addFunctionParameterNull_WhenEmptyStringParameterValueIsSet() {
        String parameterName = "foo";
        var parameterValue = "";
        RuleBuilderStep step = mock(RuleBuilderStep.class);
        Map<String, Object> params = Map.of(parameterName, parameterValue);
        when(step.parameters()).thenReturn(params);
        ParameterDescriptor descriptor = mock(ParameterDescriptor.class);
        when(descriptor.name()).thenReturn(parameterName);
        assertThat(ParserUtil.addFunctionParameter(descriptor, step)).isNull();
    }

    @Test
    public void addFunctionParameterSyntaxOk_WhenStringParameterValueIsSet() {
        String parameterName = "foo";
        var parameterValue = "bar";
        RuleBuilderStep step = mock(RuleBuilderStep.class);
        Map<String, Object> params = Map.of(parameterName, parameterValue);
        when(step.parameters()).thenReturn(params);
        ParameterDescriptor descriptor = mock(ParameterDescriptor.class);
        when(descriptor.name()).thenReturn(parameterName);
        assertThat(ParserUtil.addFunctionParameter(descriptor, step))
                .isEqualTo("    foo : \"bar\"");
    }

    @Test
    public void addFunctionParameterSyntaxOk_WhenNumericParameterValueIsSet() {
        String parameterName = "foo";
        var parameterValue = 42;
        RuleBuilderStep step = mock(RuleBuilderStep.class);
        Map<String, Object> params = Map.of(parameterName, parameterValue);
        when(step.parameters()).thenReturn(params);
        ParameterDescriptor descriptor = mock(ParameterDescriptor.class);
        when(descriptor.name()).thenReturn(parameterName);
        assertThat(ParserUtil.addFunctionParameter(descriptor, step))
                .isEqualTo("    foo : 42");
    }

    @Test
    public void addFunctionParameterSyntaxOk_WhenVariableParameterValueIsSet() {
        String parameterName = "foo";
        String parameterValue = "$bar";
        RuleBuilderStep step = mock(RuleBuilderStep.class);
        Map<String, Object> params = Map.of(parameterName, parameterValue);
        when(step.parameters()).thenReturn(params);
        ParameterDescriptor descriptor = mock(ParameterDescriptor.class);
        when(descriptor.name()).thenReturn(parameterName);
        assertThat(ParserUtil.addFunctionParameter(descriptor, step))
                .isEqualTo("    foo : bar");
    }

    @Test
    public void addFunctionParameterSyntaxOk_WhenVariableParameterStringContainsBadChar() {
        String parameterName = "foo";
        String parameterValue = "bar\"123";
        RuleBuilderStep step = mock(RuleBuilderStep.class);
        Map<String, Object> params = Map.of(parameterName, parameterValue);
        when(step.parameters()).thenReturn(params);
        ParameterDescriptor descriptor = mock(ParameterDescriptor.class);
        when(descriptor.name()).thenReturn(parameterName);
        assertThat(ParserUtil.addFunctionParameter(descriptor, step))
                .isEqualTo("    foo : \"bar\\\"123\"");
    }

    // Fragment Building

    @Test
    public void generateForFragmentThrowsException_WhenTemplateNotFound() {
        RuleBuilderStep step = mock(RuleBuilderStep.class);
        when(step.function()).thenReturn("unknown");
        assertThatThrownBy(() -> ParserUtil.generateForFragment(step, configuration))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    public void generateForFragmentThrowsException_WhenParameterNotSet() {
        RuleBuilderStep step = mock(RuleBuilderStep.class);
        when(step.function()).thenReturn("test_fragment1");
        assertThatThrownBy(() -> ParserUtil.generateForFragment(step, configuration))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    public void generateForFragmentConvertsFreemarkerTemplate() {
        RuleBuilderStep step = mock(RuleBuilderStep.class);
        when(step.function()).thenReturn("test_fragment1");
        Map<String, Object> params = Map.of("field", "my_field");
        when(step.parameters()).thenReturn(params);
        assertThat(ParserUtil.generateForFragment(step, configuration))
                .isEqualTo("let gl2_fragmentvar_v1 = $message.\"my_field\";");
    }

    @Test
    public void generateForFragmentFormatsLargeNumbersWithoutThousandSeparators() {
        final RuleBuilderStep step = mock(RuleBuilderStep.class);
        when(step.function()).thenReturn("test_numeric_fragment");
        final Map<String, Object> params = Map.of("field", "bytes", "fieldValue", 10000);
        when(step.parameters()).thenReturn(params);
        assertThat(ParserUtil.generateForFragment(step, configuration))
                .isEqualTo("( has_field(\"bytes\") && to_long($message.\"bytes\") <= 10000 )");
    }

    // Rule code injection

    @Test
    public void addFunctionParameterRejectsVariableReferenceThatIsNotAnIdentifier() {
        final RuleBuilderStep step = RuleBuilderStep.builder().function("function1")
                .parameters(Map.of("foo", "$x); lookup_clear_key(\"table\", \"key\"); let y = (1")).build();
        final ParameterDescriptor descriptor = string("foo").build();

        assertThatThrownBy(() -> ParserUtil.addFunctionParameter(descriptor, step))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("variable reference");
    }

    @Test
    public void addFunctionParameterRejectsNonScalarValues() {
        final RuleBuilderStep step = RuleBuilderStep.builder().function("function1")
                .parameters(Map.of("foo", Map.of("a); lookup_clear_key(\"table\", \"key\"", "b"))).build();
        final ParameterDescriptor descriptor = string("foo").build();

        assertThatThrownBy(() -> ParserUtil.addFunctionParameter(descriptor, step))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Unsupported value type");
    }

    @Test
    public void addFunctionParameterAcceptsBooleanAndDecimalValues() {
        final RuleBuilderStep step = RuleBuilderStep.builder().function("function1")
                .parameters(Map.of("foo", true, "bar", 1.5)).build();

        assertThat(ParserUtil.addFunctionParameter(string("foo").build(), step)).isEqualTo("    foo : true");
        assertThat(ParserUtil.addFunctionParameter(string("bar").build(), step)).isEqualTo("    bar : 1.5");
    }

    @Test
    public void generateForFragmentRejectsUnescapedDoubleQuote() {
        final RuleBuilderStep step = RuleBuilderStep.builder().function("test_fragment1")
                .parameters(Map.of("field", "x\"; lookup_clear_key(\"table\", \"key\"); let y = \"")).build();

        assertThatThrownBy(() -> ParserUtil.generateForFragment(step, configuration))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("unescaped double quote");
    }

    @Test
    public void generateForFragmentRejectsVariableReferenceThatIsNotAnIdentifier() {
        final RuleBuilderStep step = RuleBuilderStep.builder().function("test_fragment1")
                .parameters(Map.of("field", "$x; lookup_clear_key(\"table\", \"key\")")).build();

        assertThatThrownBy(() -> ParserUtil.generateForFragment(step, configuration))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("variable reference");
    }

    @Test
    public void generateForFragmentRejectsNonScalarValues() {
        final RuleBuilderStep step = RuleBuilderStep.builder().function("test_fragment1")
                .parameters(Map.of("field", List.of("a"))).build();

        assertThatThrownBy(() -> ParserUtil.generateForFragment(step, configuration))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Unsupported value type");
    }

    @Test
    public void generateForFragmentKeepsValidEscapeSequencesUnchanged() {
        final RuleBuilderStep step = RuleBuilderStep.builder().function("test_fragment1")
                .parameters(Map.of("field", "a\\\\d\\\"b\\u00e4")).build();

        assertThat(ParserUtil.generateForFragment(step, configuration))
                .isEqualTo("let gl2_fragmentvar_v1 = $message.\"a\\\\d\\\"b\\u00e4\";");
    }

    @Test
    public void generateForFragmentAcceptsVariableReference() {
        final RuleBuilderStep step = RuleBuilderStep.builder().function("test_fragment1")
                .parameters(Map.of("field", "$output_1")).build();

        assertThat(ParserUtil.generateForFragment(step, configuration))
                .isEqualTo("let gl2_fragmentvar_v1 = $message.output_1;");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "",
            "plain text\nwith newline",
            "\\b\\t\\n\\f\\r\\\"\\'\\\\",
            "\\0\\12\\377\\777",
            "\\u00e4\\uABCD"
    })
    public void requireStringLiteralContentReturnsValidValueUnchanged(String value) {
        assertThat(ParserUtil.requireStringLiteralContent(value, "value")).isEqualTo(value);
    }

    @ParameterizedTest
    @ValueSource(strings = {"\"", "a\\", "\\d", "\\u12", "\\u12G4", "\\\\\""})
    public void requireStringLiteralContentRejectsInvalidValue(String value) {
        assertThatThrownBy(() -> ParserUtil.requireStringLiteralContent(value, "value"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    public void requireStringLiteralContentHandlesLongValues() {
        final String value = "a\\n".repeat(1_000_000);
        assertThat(ParserUtil.requireStringLiteralContent(value, "value")).isSameAs(value);
    }

    @Test
    public void requireIdentifier() {
        assertThat(ParserUtil.requireIdentifier("output_1", "variable")).isEqualTo("output_1");
        assertThat(ParserUtil.requireIdentifier("_x", "variable")).isEqualTo("_x");

        assertThatThrownBy(() -> ParserUtil.requireIdentifier("1x", "variable")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> ParserUtil.requireIdentifier("x y", "variable")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> ParserUtil.requireIdentifier("`x`", "variable")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> ParserUtil.requireIdentifier("x\"", "variable")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> ParserUtil.requireIdentifier("", "variable")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> ParserUtil.requireIdentifier(null, "variable")).isInstanceOf(IllegalArgumentException.class);
    }

}
