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

/**
 * What a consumer requires of a certificate bundle, beyond the checks {@link ChainValidator#validate} always does.
 *
 * @param firstMustBeCa           the first certificate must be a CA that may sign certificates
 * @param mustReachSelfSignedRoot the chain must end in a self-signed certificate
 * @param firstKey                the key algorithms accepted for the first certificate
 * @param minRemainingValidity    how long the first certificate must remain valid
 */
public record ChainRequirements(boolean firstMustBeCa,
                                boolean mustReachSelfSignedRoot,
                                AllowedKeys firstKey,
                                Duration minRemainingValidity) {
    public ChainRequirements {
        Objects.requireNonNull(firstKey, "firstKey");
        Objects.requireNonNull(minRemainingValidity, "minRemainingValidity");
    }
}
