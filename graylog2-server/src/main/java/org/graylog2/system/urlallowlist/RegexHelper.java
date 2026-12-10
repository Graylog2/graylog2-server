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
package org.graylog2.system.urlallowlist;

import org.apache.commons.lang3.StringUtils;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Utility class to help creating an appropriate regex to be used in an allowlist entry.
 */
public class RegexHelper {
    /**
     * <p>
     * Replaces all placeholders in a "url template" with {@code .*?}, quotes everything else and adds {@code ^} and
     * {@code $} to it.
     * </p>
     * <p>
     * An example:
     * </p>
     * <p>
     * <pre>https://example.com/api/lookup?key=${key}</pre>
     * will become
     * <pre>^\Qhttps://example.com/api/lookup?key=\E.*?$</pre>
     * </p>
     * <p>
     * Consecutive placeholders are collapsed into a single {@code .*?}. A template that only consists of placeholders
     * results in {@code ^$}, which doesn't match any URL, instead of a regex that matches every URL.
     * </p>
     */
    public String createRegexForUrlTemplate(String url, String placeholder) {
        if (StringUtils.isEmpty(placeholder)) {
            return createRegexForUrl(url);
        }
        // Use a negative limit to keep leading and trailing empty parts, so that placeholders at the start or end of
        // the URL are replaced with a wildcard as well.
        final List<String> parts = new ArrayList<>(Arrays.asList(url.split(Pattern.quote(placeholder), -1)));
        if (parts.stream().allMatch(String::isEmpty)) {
            return "^$";
        }
        // Empty parts between consecutive placeholders would only add redundant wildcards.
        if (parts.size() > 2) {
            parts.subList(1, parts.size() - 1).removeIf(String::isEmpty);
        }
        final String transformedUrl = parts.stream()
                .map(part -> part.isEmpty() ? part : Pattern.quote(part))
                .collect(Collectors.joining(".*?"));
        return "^" + transformedUrl + "$";
    }

    /**
     * Quotes the url and adds a {@code ^} and {@code $}.
     */
    public String createRegexForUrl(String url) {
        return "^" + Pattern.quote(url) + "$";
    }
}
