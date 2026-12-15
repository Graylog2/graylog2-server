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
package org.graylog.security.pki;

import java.util.Arrays;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;

import static org.graylog2.shared.utilities.StringUtils.f;

/**
 * The key algorithms a profile or a chain check accepts.
 */
public final class AllowedKeys {
    private final Predicate<Algorithm> predicate;
    private final String description;

    private AllowedKeys(Predicate<Algorithm> predicate, String description) {
        this.predicate = predicate;
        this.description = description;
    }

    /**
     * Accepts exactly the given algorithms.
     */
    public static AllowedKeys of(Algorithm... algorithms) {
        final Set<Algorithm> set = Set.copyOf(Arrays.asList(algorithms));
        final String description = Arrays.stream(algorithms).map(Algorithm::id).collect(Collectors.joining(", "));
        return new AllowedKeys(set::contains, description);
    }

    /**
     * Accepts RSA keys of the given size or larger.
     */
    public static AllowedKeys rsaAtLeast(int bits) {
        return new AllowedKeys(algorithm -> algorithm instanceof Rsa(int size) && size >= bits,
                f("RSA of %d bits or more", bits));
    }

    /**
     * Accepts no key. For profiles that only issue certificates for keys the core generates.
     */
    public static AllowedKeys none() {
        return new AllowedKeys(algorithm -> false, "none");
    }

    public AllowedKeys or(AllowedKeys other) {
        return new AllowedKeys(predicate.or(other.predicate), f("%s, %s", description, other.description));
    }

    public boolean allows(Algorithm algorithm) {
        return predicate.test(algorithm);
    }

    @Override
    public String toString() {
        return description;
    }
}
