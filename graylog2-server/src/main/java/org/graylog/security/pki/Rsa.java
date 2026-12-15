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

import static org.graylog2.shared.utilities.StringUtils.f;

/**
 * RSA with a modulus of the given size. The size is part of the type because existing keys, such as a stored
 * Data Node CA, can have any size and must still be recognised.
 */
public record Rsa(int bits) implements Algorithm {
    public Rsa {
        if (bits <= 0) {
            throw new IllegalArgumentException(f("RSA key size must be positive, but was %d", bits));
        }
    }

    @Override
    public String id() {
        return f("RSA-%d", bits);
    }

    /**
     * PKCS#1 v1.5 padding, not RSA-PSS: certificates signed with PSS still fail in some clients and tools.
     */
    @Override
    public String signatureAlgorithm() {
        return "SHA384withRSA";
    }
}
