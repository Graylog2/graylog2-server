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

import org.bouncycastle.jce.provider.BouncyCastleProvider;

import java.security.Security;

/**
 * The one place in the PKI core that knows which JCA provider does the cryptographic work.
 */
final class PkiProvider {
    static {
        if (Security.getProvider(BouncyCastleProvider.PROVIDER_NAME) == null) {
            Security.addProvider(new BouncyCastleProvider());
        }
    }

    private PkiProvider() {
    }

    /**
     * @return the provider name to pass to JCA and BouncyCastle builders. Calling this method registers the
     * provider if that has not happened yet.
     */
    static String name() {
        return BouncyCastleProvider.PROVIDER_NAME;
    }
}
