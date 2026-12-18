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

import org.graylog.security.pki.Algorithms;
import org.graylog.security.pki.AllowedKeys;
import org.graylog.security.pki.CaProfile;
import org.graylog.security.pki.IssuanceProfile;
import org.graylog.security.pki.SanPolicy;
import org.graylog.security.pki.SubjectName;
import org.graylog.security.pki.SubjectPolicy;
import org.graylog.security.pki.Usage;
import org.graylog2.indexer.security.IndexerAdminCertConstants;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;

/**
 * The kinds of certificate the Data Node CA issues, and the CA itself.
 * <p>
 * OpenSearch gives every certificate with the subject {@code CN=graylog-admin} full access. Only
 * {@link #OPENSEARCH_ADMIN} issues that name; the profiles that take a subject from outside reserve it.
 */
public final class DataNodeProfiles {
    private static final Logger LOG = LoggerFactory.getLogger(DataNodeProfiles.class);

    /**
     * The keys a Data Node may bring, and the keys an uploaded CA may have.
     */
    public static final AllowedKeys ALLOWED_KEYS = AllowedKeys.rsaAtLeast(3072).or(AllowedKeys.of(Algorithms.ECDSA_P384));

    public static final Duration PLACEHOLDER_LIFETIME = Duration.ofDays(99 * 365);
    public static final Duration OPENSEARCH_ADMIN_LIFETIME = Duration.ofMinutes(15);

    private static final Duration MAX_LIFETIME = Duration.ofDays(5 * 365);

    /**
     * The certificate a Data Node runs OpenSearch and its REST API with. The node holds the key and sends a CSR.
     * <p>
     * The subject is the CSR's, byte for byte, and the caller computes the subject alternative names with
     * {@link NodeSans}. OpenSearch only hot-reloads a renewed certificate if both are the same as before.
     */
    public static final IssuanceProfile NODE = IssuanceProfile.builder("datanode-node")
            .subjectKeys(ALLOWED_KEYS)
            .usage(Usage.TLS_SERVER_AND_CLIENT)
            .subject(SubjectPolicy.fromCsr())
            .sans(SanPolicy.FROM_REQUEST)
            .lifetime(Duration.ofDays(1), MAX_LIFETIME)
            .reservedCommonNames(IndexerAdminCertConstants.ADMIN_CN)
            .build();

    /**
     * The self-signed certificate a Data Node keeps next to its key until the CA has signed a real one. Nothing
     * trusts it. A certificate whose issuer equals its subject is how the Data Node recognises it.
     */
    public static final IssuanceProfile PLACEHOLDER = IssuanceProfile.builder("datanode-placeholder")
            .generatedKey(Algorithms.RSA_4096)
            .usage(Usage.TLS_SERVER_AND_CLIENT)
            .subject(SubjectPolicy.fixed(SubjectName.cn("datanode")))
            .sans(SanPolicy.NONE)
            .lifetime(PLACEHOLDER_LIFETIME, PLACEHOLDER_LIFETIME)
            .build();

    /**
     * A client certificate for a principal that OpenSearch maps to roles, handed out by the REST API.
     */
    public static final IssuanceProfile REST_CLIENT = IssuanceProfile.builder("datanode-rest-client")
            .generatedKey(Algorithms.RSA_4096)
            .usage(Usage.TLS_CLIENT)
            .subject(SubjectPolicy.fromRequest())
            .sans(SanPolicy.NONE)
            .lifetime(Duration.ofHours(1), MAX_LIFETIME)
            .reservedCommonNames(IndexerAdminCertConstants.ADMIN_CN)
            .build();

    /**
     * The short-lived client certificate the server uses to reach OpenSearch as administrator.
     */
    public static final IssuanceProfile OPENSEARCH_ADMIN = IssuanceProfile.builder("opensearch-admin")
            .generatedKey(Algorithms.ECDSA_P384)
            .usage(Usage.TLS_CLIENT)
            .subject(SubjectPolicy.fixed(SubjectName.cn(IndexerAdminCertConstants.ADMIN_CN)))
            .sans(SanPolicy.NONE)
            .lifetime(OPENSEARCH_ADMIN_LIFETIME, OPENSEARCH_ADMIN_LIFETIME)
            .build();

    private DataNodeProfiles() {
    }

    /**
     * The CA Graylog generates for Data Nodes. It signs end-entity certificates only.
     */
    public static CaProfile ca(Duration validity) {
        return CaProfile.withPathLength(Algorithms.RSA_4096, 0, validity);
    }

    /**
     * Brings a lifetime that was stored before the profiles had limits, such as a renewal policy's, into the
     * profile's range.
     *
     * @return the lifetime if the profile allows it, otherwise the nearest one it allows
     */
    public static Duration clampLifetime(IssuanceProfile profile, Duration lifetime) {
        final Duration clamped;
        if (lifetime.compareTo(profile.minLifetime()) < 0) {
            clamped = profile.minLifetime();
        } else if (lifetime.compareTo(profile.maxLifetime()) > 0) {
            clamped = profile.maxLifetime();
        } else {
            return lifetime;
        }
        LOG.warn("Configured certificate lifetime {} is outside the range {} to {} allowed for '{}' certificates, using {}.",
                lifetime, profile.minLifetime(), profile.maxLifetime(), profile.name(), clamped);
        return clamped;
    }
}
