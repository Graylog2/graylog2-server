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

import com.google.common.net.InetAddresses;
import org.apache.commons.lang3.StringUtils;
import org.graylog.security.pki.Algorithms;
import org.graylog.security.pki.IssuanceProfile;
import org.graylog.security.pki.Issuer;
import org.graylog.security.pki.San;
import org.graylog.security.pki.SanPolicy;
import org.graylog.security.pki.SubjectPolicy;
import org.graylog.security.pki.Usage;
import org.graylog2.indexer.security.IndexerAdminCertConstants;

import java.io.FileInputStream;
import java.io.IOException;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.KeyStore;
import java.time.Duration;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;

import static org.graylog.security.certutil.CertConstants.PKCS12;

/**
 * What the {@code certutil} commands share: the profile of the node keystores they generate, reading the CA
 * keystore, and turning the names an operator typed into subject alternative names.
 */
final class CertutilSupport {
    static final Duration CA_VALIDITY = Duration.ofDays(10 * 365);
    static final Duration MAX_NODE_LIFETIME = Duration.ofDays(10 * 365);

    /**
     * A certificate with a generated key for a Data Node whose operator manages certificates by hand, for the
     * OpenSearch transport or HTTP layer.
     */
    static final IssuanceProfile NODE_KEYSTORE = IssuanceProfile.builder("certutil-node")
            .generatedKey(Algorithms.RSA_4096)
            .usage(Usage.TLS_SERVER_AND_CLIENT)
            .subject(SubjectPolicy.fromRequest())
            .sans(SanPolicy.FROM_REQUEST)
            .lifetime(Duration.ofDays(1), MAX_NODE_LIFETIME)
            .reservedCommonNames(IndexerAdminCertConstants.ADMIN_CN)
            .build();

    private CertutilSupport() {
    }

    /**
     * Reads the CA from a PKCS#12 file that uses one password for the file and the key.
     */
    static Issuer loadCa(Path caKeystorePath, char[] password) throws IOException, GeneralSecurityException {
        final KeyStore caKeystore = KeyStore.getInstance(PKCS12);
        try (FileInputStream fis = new FileInputStream(caKeystorePath.toFile())) {
            caKeystore.load(fis, password);
        }
        return CaIssuers.fromKeystore(caKeystore, password);
    }

    /**
     * @return one subject alternative name per distinct, non-blank name, in the given order. A name that is an
     * IP address becomes an IP entry, everything else a DNS entry.
     */
    static List<San> toSans(Collection<String> names) {
        final LinkedHashSet<San> sans = new LinkedHashSet<>();
        for (final String name : names) {
            if (StringUtils.isNotBlank(name)) {
                final String stripped = name.strip();
                sans.add(InetAddresses.isInetAddress(stripped)
                        ? new San.Ip(InetAddresses.forString(stripped))
                        : new San.Dns(stripped));
            }
        }
        return List.copyOf(sans);
    }
}
