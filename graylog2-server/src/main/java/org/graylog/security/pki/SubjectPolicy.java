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

import java.util.Objects;

/**
 * Where a certificate's subject comes from.
 */
public sealed interface SubjectPolicy permits SubjectPolicy.FromRequest, SubjectPolicy.FromCsr, SubjectPolicy.Fixed {

    /** The caller supplies the subject. A subject in a CSR is ignored. */
    record FromRequest() implements SubjectPolicy {
    }

    /** The subject is copied exactly as the CSR encodes it. Only usable when issuing from a CSR. */
    record FromCsr() implements SubjectPolicy {
    }

    /** The profile sets the subject. A request that supplies one is rejected. */
    record Fixed(SubjectName name) implements SubjectPolicy {
        public Fixed {
            Objects.requireNonNull(name, "name");
        }
    }

    static SubjectPolicy fromRequest() {
        return new FromRequest();
    }

    static SubjectPolicy fromCsr() {
        return new FromCsr();
    }

    static SubjectPolicy fixed(SubjectName name) {
        return new Fixed(name);
    }
}
