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
 * ECDSA on a NIST prime curve.
 */
public enum Ecdsa implements Algorithm {
    P256("ECDSA-P256", "secp256r1", "SHA256withECDSA"),
    P384("ECDSA-P384", "secp384r1", "SHA384withECDSA");

    private final String id;
    private final String curveName;
    private final String signatureAlgorithm;

    Ecdsa(String id, String curveName, String signatureAlgorithm) {
        this.id = id;
        this.curveName = curveName;
        this.signatureAlgorithm = signatureAlgorithm;
    }

    @Override
    public String id() {
        return id;
    }

    /**
     * @return the SEC name of the curve, as JCA expects it
     */
    public String curveName() {
        return curveName;
    }

    @Override
    public String signatureAlgorithm() {
        return signatureAlgorithm;
    }

    @Override
    public boolean isKeyType(String jcaName) {
        return "EC".equals(jcaName) || "ECDSA".equals(jcaName);
    }
}
