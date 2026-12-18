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
package org.graylog.security.certutil;

import org.graylog.security.pki.Issuer;
import org.graylog.security.pki.PkiException;

import java.security.GeneralSecurityException;
import java.security.KeyStore;

import static org.graylog.security.certutil.CertConstants.CA_KEY_ALIAS;
import static org.graylog2.shared.utilities.StringUtils.f;

/**
 * Turns the Data Node CA, as it is stored in a PKCS#12 keystore under the alias {@code ca}, into an
 * {@link Issuer} the PKI core can sign with.
 */
final class CaIssuers {
    private CaIssuers() {
    }

    /**
     * @param keyPassword the password of the key entry
     * @throws CaKeystoreException if the keystore holds no usable CA under the alias {@code ca}
     */
    static Issuer fromKeystore(KeyStore keyStore, char[] keyPassword) {
        try {
            return Issuer.fromKeyStore(keyStore, CA_KEY_ALIAS, keyPassword);
        } catch (GeneralSecurityException e) {
            throw new CaKeystoreException(e);
        } catch (IllegalArgumentException | PkiException e) {
            throw new CaKeystoreException(f("The stored CA cannot be used for signing: %s", e.getMessage()));
        }
    }
}
