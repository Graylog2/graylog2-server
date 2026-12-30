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
 * What an end-entity certificate is for. Stands in for key usage and extended key usage together: the core
 * derives both from this value and the subject key's family, so a profile cannot ask for a combination that is
 * wrong for its key.
 */
public enum Usage {
    TLS_SERVER,
    TLS_CLIENT,
    TLS_SERVER_AND_CLIENT,
    /** Signs data outside TLS, for example SAML messages. No extended key usage. */
    SIGNATURE
}
