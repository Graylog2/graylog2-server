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

import io.krakens.grok.api.Grok;
import io.krakens.grok.api.GrokCompiler;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.graylog2.grok.GrokPattern;
import org.graylog2.grok.GrokPatternService;

import java.util.Map;

@Singleton
public class GrokPatternTester {
    private final GrokPatternService grokPatternService;
    private final SafePattern safePattern;

    @Inject
    public GrokPatternTester(GrokPatternService grokPatternService, SafePattern safePattern) {
        this.grokPatternService = grokPatternService;
        this.safePattern = safePattern;
    }

    public Map<String, Object> match(String expression, boolean namedCapturesOnly, Map<String, String> extraPatterns, String input) {
        final GrokCompiler grokCompiler = GrokCompiler.newInstance();
        for (GrokPattern storedPattern : grokPatternService.loadAll()) {
            grokCompiler.register(storedPattern.name(), storedPattern.pattern());
        }
        grokCompiler.register(extraPatterns);

        final Grok grok;
        try {
            grok = grokCompiler.compile(expression, namedCapturesOnly);
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (RuntimeException e) {
            throw new IllegalArgumentException(e.getMessage(), e);
        }

        try {
            return grok.match(safePattern.timeLimitedInput(input)).captureFlattened();
        } catch (TimeLimitedCharSequence.TimeoutException e) {
            throw new IllegalArgumentException("Pattern matching took too long. Simplify the pattern to avoid excessive backtracking.");
        } catch (StackOverflowError e) {
            throw new IllegalArgumentException("Pattern caused a stack overflow during matching. Simplify the pattern to avoid deeply nested or repeated groups.");
        }
    }
}
