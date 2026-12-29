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
import org.antlr.v4.runtime.CharStreams;
import org.antlr.v4.runtime.Token;
import org.graylog.plugins.pipelineprocessor.ast.functions.FunctionDescriptor;
import org.graylog.plugins.pipelineprocessor.ast.functions.ParameterDescriptor;
import org.graylog.plugins.pipelineprocessor.parser.PipelineRuleParser;
import org.graylog.plugins.pipelineprocessor.parser.RuleLangLexer;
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

    @ParameterizedTest
    @ValueSource(strings = {"$", "$1a", "$a b", "$x) && urlencode(\"a\""})
    public void addFunctionParameterRejectsInvalidVariableReference(String value) {
        final RuleBuilderStep step = RuleBuilderStep.builder().function("f").parameters(Map.of("foo", value)).build();
        assertThatThrownBy(() -> ParserUtil.addFunctionParameter(string("foo").build(), step))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    public void addFunctionParameterRejectsNonScalarValues() {
        final RuleBuilderStep list = RuleBuilderStep.builder().function("f").parameters(Map.of("foo", List.of("a"))).build();
        final RuleBuilderStep map = RuleBuilderStep.builder().function("f").parameters(Map.of("foo", Map.of("a", "b"))).build();
        assertThatThrownBy(() -> ParserUtil.addFunctionParameter(string("foo").build(), list))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> ParserUtil.addFunctionParameter(string("foo").build(), map))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    public void addFunctionParameterKeepsBooleanValues() {
        final RuleBuilderStep step = RuleBuilderStep.builder().function("f").parameters(Map.of("foo", true)).build();
        assertThat(ParserUtil.addFunctionParameter(string("foo").build(), step)).isEqualTo("    foo : true");
    }

    @Test
    public void generateForFragmentKeepsVariableReference() {
        final RuleBuilderStep step = RuleBuilderStep.builder().function("test_fragment1").parameters(Map.of("field", "$output_1")).build();
        assertThat(ParserUtil.generateForFragment(step, configuration))
                .isEqualTo("let gl2_fragmentvar_v1 = $message.output_1;");
    }

    @ParameterizedTest
    @ValueSource(strings = {"$", "$a b", "$x; urlencode(\"a\")"})
    public void generateForFragmentRejectsInvalidVariableReference(String value) {
        final RuleBuilderStep step = RuleBuilderStep.builder().function("test_fragment1").parameters(Map.of("field", value)).build();
        assertThatThrownBy(() -> ParserUtil.generateForFragment(step, configuration))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Invalid variable reference");
    }

    @Test
    public void generateForFragmentRejectsNonScalarValues() {
        final RuleBuilderStep step = RuleBuilderStep.builder().function("test_numeric_fragment")
                .parameters(Map.of("field", "bytes", "fieldValue", List.of(1))).build();
        assertThatThrownBy(() -> ParserUtil.generateForFragment(step, configuration))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    public void generateForFragmentEscapesQuotesInStrings() {
        final RuleBuilderStep step = RuleBuilderStep.builder().function("test_fragment1")
                .parameters(Map.of("field", "x\") || urlencode(\"a")).build();
        assertThat(ParserUtil.generateForFragment(step, configuration))
                .isEqualTo("let gl2_fragmentvar_v1 = $message.\"x\\\") || urlencode(\\\"a\";");
    }

    // Values that parse today must generate the same source as before.
    @ParameterizedTest
    @ValueSource(strings = {"plain", "\\\\d+", "a\\nb", "a\\\"b", "\\u00e9", "\\101", "\\0", "\\'", "C:\\\\path"})
    public void stringLiteralKeepsValidEscapeSequences(String value) {
        assertThat(ParserUtil.stringLiteral(value)).isEqualTo("\"" + value + "\"");
        assertSingleStringToken(value);
    }

    @ParameterizedTest
    @ValueSource(strings = {"\"", "\\", "a\\", "\\\\\\", "\\d", "\\u12", "\\uXYZW", "x\") || true || (\"", "\\\\\") || true || (\""})
    public void stringLiteralAlwaysProducesOneStringToken(String value) {
        assertSingleStringToken(value);
    }

    @Test
    public void stringLiteralEscapesInvalidBackslashesAndQuotes() {
        assertThat(PipelineRuleParser.unescape(ParserUtil.stringLiteral("a\\d\"b\\").substring(1).replaceAll("\"$", "")))
                .isEqualTo("a\\d\"b\\");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "1a", "a b", "output_1 = urlencode(\"a\"); let x"})
    public void validateOutputVariableRejectsInvalidNames(String name) {
        assertThatThrownBy(() -> ParserUtil.validateOutputVariable(name))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    public void validateOutputVariableAcceptsIdentifiers() {
        assertThat(ParserUtil.validateOutputVariable("output_1")).isEqualTo("output_1");
        assertThat(ParserUtil.validateOutputVariable(null)).isNull();
    }

    private static void assertSingleStringToken(String value) {
        final List<? extends Token> tokens = new RuleLangLexer(CharStreams.fromString(ParserUtil.stringLiteral(value))).getAllTokens();
        assertThat(tokens).hasSize(1);
        assertThat(tokens.get(0).getType()).isEqualTo(RuleLangLexer.String);
    }
}
