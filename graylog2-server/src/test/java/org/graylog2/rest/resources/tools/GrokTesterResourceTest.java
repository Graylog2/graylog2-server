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
package org.graylog2.rest.resources.tools;

import jakarta.ws.rs.ForbiddenException;
import org.graylog2.events.ClusterEventBus;
import org.graylog2.grok.GrokPattern;
import org.graylog2.grok.InMemoryGrokPatternService;
import org.graylog2.rest.resources.tools.responses.GrokTesterResponse;
import org.graylog2.shared.SuppressForbidden;
import org.graylog2.shared.bindings.GuiceInjectorHolder;
import org.graylog2.shared.security.RestPermissions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.Clock;
import java.util.Arrays;
import java.util.Collections;
import java.util.Set;
import java.util.concurrent.Executors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

public class GrokTesterResourceTest {
    static {
        GuiceInjectorHolder.createInjector(Collections.emptyList());
    }

    private InMemoryGrokPatternService grokPatternService;
    private GrokTesterResource resource;

    @BeforeEach
    @SuppressForbidden("Using Executors.newSingleThreadExecutor() is okay in tests")
    public void setUp() throws Exception {
        final ClusterEventBus clusterEventBus = new ClusterEventBus("cluster-event-bus", Executors.newSingleThreadExecutor());
        grokPatternService = new InMemoryGrokPatternService(clusterEventBus);
        grokPatternService.save(GrokPattern.create("NUMBER", "[0-9]+"));
        resource = new PermittedTestResource(grokPatternService, Set.of(RestPermissions.INPUTS_CREATE, RestPermissions.INPUTS_EDIT));
    }

    @Test
    public void testGrokWithValidPatternAndMatch() {
        final GrokTesterResponse response = resource.grokTest("%{NUMBER}", "abc 1234", false);
        assertThat(response.matched()).isTrue();
        assertThat(response.pattern()).isEqualTo("%{NUMBER}");
        assertThat(response.string()).isEqualTo("abc 1234");
        assertThat(response.matches()).containsOnly(GrokTesterResponse.Match.create("NUMBER", "1234"));
        assertThat(response.errorMessage()).isNullOrEmpty();
    }

    @Test
    public void testGrokWithValidPatternAndNoMatch() {
        final GrokTesterResponse response = resource.grokTest("%{NUMBER}", "abc def", false);
        assertThat(response.matched()).isFalse();
        assertThat(response.pattern()).isEqualTo("%{NUMBER}");
        assertThat(response.string()).isEqualTo("abc def");
        assertThat(response.matches()).isEmpty();
        assertThat(response.errorMessage()).isNullOrEmpty();
    }

    @Test
    public void testGrokWithInvalidPattern() {
        final GrokTesterResponse response = resource.grokTest("%{NUMBER", "abc 1234", false);
        assertThat(response.matched()).isFalse();
        assertThat(response.pattern()).isEqualTo("%{NUMBER");
        assertThat(response.string()).isEqualTo("abc 1234");
        assertThat(response.errorMessage()).startsWith("Illegal repetition near index 2");
    }

    @Test
    public void testGrokWithMissingPattern() {
        final GrokTesterResponse response = resource.grokTest("%{FOOBAR} %{NUMBER}", "abc 1234", false);
        assertThat(response.matched()).isFalse();
        assertThat(response.pattern()).isEqualTo("%{FOOBAR} %{NUMBER}");
        assertThat(response.string()).isEqualTo("abc 1234");
        assertThat(response.errorMessage()).isEqualTo("No definition for key 'FOOBAR' found, aborting");
    }

    @Test
    public void testGrokWithEmptyPattern() {
        final GrokTesterResponse response = resource.grokTest("", "abc 1234", false);
        assertThat(response.matched()).isFalse();
        assertThat(response.pattern()).isEqualTo("");
        assertThat(response.string()).isEqualTo("abc 1234");
        assertThat(response.errorMessage()).isEqualTo("{pattern} should not be empty or null");
    }

    @Test
    public void testGrokWithEmptyTestString() {
        final GrokTesterResponse response = resource.grokTest("%{NUMBER}", "", false);
        assertThat(response.matched()).isFalse();
        assertThat(response.pattern()).isEqualTo("%{NUMBER}");
        assertThat(response.string()).isEqualTo("");
        assertThat(response.errorMessage()).isNullOrEmpty();
    }

    @Test
    public void testGrokWithNestedQuantifierReturnsErrorInsteadOfCrashing() {
        final String longInput = "a]".repeat(5000);
        final GrokTesterResponse response = resource.grokTest("(?<msg>(.|\r|\n)*)", longInput, false);
        assertThat(response.matched()).isFalse();
        assertThat(response.errorMessage()).contains("stack overflow");
    }

    @Test
    public void testGrokWithCharacterClassDoesNotOverflow() {
        final String longInput = "a]".repeat(5000);
        final GrokTesterResponse response = resource.grokTest("(?<msg>[\\s\\S]*)", longInput, false);
        assertThat(response.matched()).isTrue();
        assertThat(response.errorMessage()).isNullOrEmpty();
    }

    @Test
    @Timeout(value = 5, threadMode = Timeout.ThreadMode.SEPARATE_THREAD)
    public void testGrokAbortsCatastrophicBacktracking() {
        final GrokTesterResource shortTimeout = new PermittedTestResource(
                grokPatternService, Set.of(RestPermissions.INPUTS_CREATE), new SafePattern(Clock.systemUTC(), 50));
        final GrokTesterResponse response = shortTimeout.grokTest("(.*a){12}$", "a".repeat(30) + "!", false);
        assertThat(response.matched()).isFalse();
        assertThat(response.errorMessage()).contains("took too long");
    }

    @Test
    public void testGrokWithNamedCapturesOnlyOmitsUnnamedCaptures() {
        final GrokTesterResponse response = resource.grokTest("%{NUMBER} %{NUMBER:n}", "1 2", true);
        assertThat(response.matches()).containsOnly(GrokTesterResponse.Match.create("n", "2"));
    }

    @Test
    public void testGrokWithDuplicateTypedFieldReturnsError() {
        final GrokTesterResponse response = resource.grokTest("%{NUMBER:a:int} %{NUMBER:a:long}", "1 2", false);
        assertThat(response.matched()).isFalse();
        assertThat(response.errorMessage()).contains("Duplicate key a");
    }

    @Test
    public void testGrokIsForbiddenWithoutInputsCreateOrEdit() {
        final GrokTesterResource reader = new PermittedTestResource(grokPatternService, Set.of(RestPermissions.INPUTS_READ));
        assertThatThrownBy(() -> reader.grokTest("%{NUMBER}", "abc 1234", false)).isInstanceOf(ForbiddenException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {RestPermissions.INPUTS_CREATE, RestPermissions.INPUTS_EDIT})
    public void testGrokIsAllowedWithInputsCreateOrEdit(String permission) {
        final GrokTesterResource editor = new PermittedTestResource(grokPatternService, Set.of(permission));
        assertThat(editor.grokTest("%{NUMBER}", "abc 1234", false).matched()).isTrue();
    }

    static class PermittedTestResource extends GrokTesterResource {
        private final Set<String> permissions;

        PermittedTestResource(InMemoryGrokPatternService grokPatternService, Set<String> permissions) {
            this(grokPatternService, permissions, new SafePattern(Clock.systemUTC()));
        }

        PermittedTestResource(InMemoryGrokPatternService grokPatternService, Set<String> permissions, SafePattern safePattern) {
            super(new GrokPatternTester(grokPatternService, safePattern));
            this.permissions = permissions;
        }

        @Override
        protected boolean isAnyPermitted(String... permissions) {
            return Arrays.stream(permissions).anyMatch(this.permissions::contains);
        }
    }
}
