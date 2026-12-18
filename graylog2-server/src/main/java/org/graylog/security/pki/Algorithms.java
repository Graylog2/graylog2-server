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

/**
 * The algorithms Graylog generates keys for. Other RSA sizes exist as {@link Rsa} values, because stored CAs and
 * submitted requests may carry them; see {@link Algorithm#of(java.security.PublicKey)}.
 */
public final class Algorithms {
    public static final Algorithm ED25519 = EdDsa.ED25519;
    public static final Algorithm RSA_3072 = new Rsa(3072);
    public static final Algorithm RSA_4096 = new Rsa(4096);
    public static final Algorithm ECDSA_P256 = Ecdsa.P256;
    public static final Algorithm ECDSA_P384 = Ecdsa.P384;

    private Algorithms() {
    }
}
