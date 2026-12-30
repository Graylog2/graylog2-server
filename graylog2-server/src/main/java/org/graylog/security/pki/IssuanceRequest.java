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

import jakarta.annotation.Nullable;

import java.time.Duration;
import java.util.List;
import java.util.Objects;

/**
 * What a caller asks for when issuing one certificate. The profile decides which parts it may supply.
 *
 * @param subject  the subject, or null where the profile takes it from the CSR or fixes it
 * @param sans     the subject alternative names, empty where the profile allows none
 * @param lifetime how long the certificate should be valid from now
 */
public record IssuanceRequest(@Nullable SubjectName subject, List<San> sans, Duration lifetime) {
    public IssuanceRequest {
        sans = List.copyOf(sans);
        Objects.requireNonNull(lifetime, "lifetime");
    }

    public static IssuanceRequest of(Duration lifetime) {
        return new IssuanceRequest(null, List.of(), lifetime);
    }

    public static IssuanceRequest of(SubjectName subject, Duration lifetime) {
        return new IssuanceRequest(subject, List.of(), lifetime);
    }

    public static IssuanceRequest of(SubjectName subject, List<San> sans, Duration lifetime) {
        return new IssuanceRequest(subject, sans, lifetime);
    }

    public static IssuanceRequest of(List<San> sans, Duration lifetime) {
        return new IssuanceRequest(null, sans, lifetime);
    }
}
