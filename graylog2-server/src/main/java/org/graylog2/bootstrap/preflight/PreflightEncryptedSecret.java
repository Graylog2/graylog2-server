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
package org.graylog2.bootstrap.preflight;

import org.graylog2.security.encryption.EncryptedValue;
import org.graylog2.security.encryption.EncryptedValueService;

public record PreflightEncryptedSecret(EncryptedValue encryptedSecret) {

    /**
     * Checks whether this is the given password_secret, encrypted with itself. Unlike {@link EncryptedValueService#decrypt},
     * this doesn't log an error if it is encrypted with a different secret.
     */
    public boolean holdsSecret(String passwordSecret) {
        try {
            return passwordSecret.equals(new EncryptedValueService(passwordSecret).tryDecrypt(encryptedSecret));
        } catch (Exception e) {
            return false;
        }
    }
}
