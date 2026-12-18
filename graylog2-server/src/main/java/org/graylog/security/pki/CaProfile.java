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

import java.time.Duration;
import java.util.Objects;
import java.util.OptionalInt;

import static org.graylog2.shared.utilities.StringUtils.f;

/**
 * The policy for a CA certificate.
 *
 * @param key        the algorithm of the CA's own key. Independent of the algorithm of the CA that signs it.
 * @param pathLength how many CA levels may follow below this CA. Empty means no limit, 0 means the CA can only
 *                   sign end-entity certificates.
 * @param validity   how long the CA certificate is valid
 */
public record CaProfile(Algorithm key, OptionalInt pathLength, Duration validity) {
    public CaProfile {
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(pathLength, "pathLength");
        Objects.requireNonNull(validity, "validity");
        if (pathLength.isPresent() && pathLength.getAsInt() < 0) {
            throw new IllegalArgumentException(f("Path length must not be negative, but was %d", pathLength.getAsInt()));
        }
        if (validity.isNegative() || validity.isZero()) {
            throw new IllegalArgumentException(f("CA validity must be positive, but was %s", validity));
        }
    }

    public static CaProfile unlimited(Algorithm key, Duration validity) {
        return new CaProfile(key, OptionalInt.empty(), validity);
    }

    public static CaProfile withPathLength(Algorithm key, int pathLength, Duration validity) {
        return new CaProfile(key, OptionalInt.of(pathLength), validity);
    }
}
