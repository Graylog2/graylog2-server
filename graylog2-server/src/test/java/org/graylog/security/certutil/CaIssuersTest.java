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
import org.graylog.security.pki.CaProfile;
import org.graylog.security.pki.CertificateIssuer;
import org.graylog.security.pki.GeneratedCertificate;
import org.graylog.security.pki.IssuanceProfile;
import org.graylog.security.pki.IssuanceRequest;
import org.graylog.security.pki.Issuer;
import org.graylog.security.pki.SubjectName;
import org.graylog.security.pki.SubjectPolicy;
import org.graylog.security.pki.Usage;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.security.KeyStore;
import java.security.PrivateKey;
import java.security.cert.X509Certificate;
import java.time.Clock;
import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CaIssuersTest {
    private static final char[] PASSWORD = "ca-keystore-password".toCharArray();
    private static final Duration VALIDITY = Duration.ofDays(365);
    private static final CertificateIssuer ISSUER = new CertificateIssuer(Clock.systemUTC());

    private static GeneratedCertificate root;
    private static GeneratedCertificate intermediate;

    @BeforeAll
    static void createCas() {
        root = ISSUER.createRootCa(CaProfile.unlimited(Algorithms.ECDSA_P384, VALIDITY), SubjectName.cn("Root"));
        intermediate = ISSUER.createIntermediateCa(CaProfile.withPathLength(Algorithms.ECDSA_P384, 0, VALIDITY),
                root.asIssuer(), SubjectName.cn("Intermediate"));
    }

    @Test
    void readsARootCa() throws Exception {
        final Issuer issuer = CaIssuers.fromKeystore(keystore("ca", root.privateKey(), root.certificate()), PASSWORD);

        assertThat(issuer.certificate()).isEqualTo(root.certificate());
        assertThat(issuer.privateKey()).isEqualTo(root.privateKey());
        assertThat(issuer.chain()).isEmpty();
    }

    @Test
    void readsAnIntermediateCaWithTheCertificatesAboveIt() throws Exception {
        final KeyStore keystore = keystore("ca", intermediate.privateKey(), intermediate.certificate(), root.certificate());

        final Issuer issuer = CaIssuers.fromKeystore(keystore, PASSWORD);

        assertThat(issuer.certificate()).isEqualTo(intermediate.certificate());
        assertThat(issuer.chain()).containsExactly(root.certificate());
    }

    @Test
    void rejectsAKeystoreWithoutTheCaAlias() throws Exception {
        final KeyStore keystore = keystore("something-else", root.privateKey(), root.certificate());

        assertThatThrownBy(() -> CaIssuers.fromKeystore(keystore, PASSWORD))
                .isInstanceOf(CaKeystoreException.class)
                .hasMessageContaining("alias <ca>");
    }

    @Test
    void rejectsACertificateThatIsNoCa() throws Exception {
        final IssuanceProfile profile = IssuanceProfile.builder("test-leaf")
                .generatedKey(Algorithms.ECDSA_P384)
                .usage(Usage.TLS_SERVER)
                .subject(SubjectPolicy.fromRequest())
                .build();
        final GeneratedCertificate leaf = ISSUER.selfSigned(profile, IssuanceRequest.of(SubjectName.cn("leaf"), VALIDITY));
        final KeyStore keystore = keystore("ca", leaf.privateKey(), leaf.certificate());

        assertThatThrownBy(() -> CaIssuers.fromKeystore(keystore, PASSWORD))
                .isInstanceOf(CaKeystoreException.class)
                .hasMessageContaining("is not a CA");
    }

    @Test
    void rejectsAKeyThatBelongsToAnotherCertificate() throws Exception {
        final KeyStore keystore = keystore("ca", intermediate.privateKey(), root.certificate());

        assertThatThrownBy(() -> CaIssuers.fromKeystore(keystore, PASSWORD))
                .isInstanceOf(CaKeystoreException.class)
                .hasMessageContaining("does not belong");
    }

    private static KeyStore keystore(String alias, PrivateKey key, X509Certificate... chain) throws Exception {
        final KeyStore keystore = KeyStore.getInstance("PKCS12");
        keystore.load(null, null);
        keystore.setKeyEntry(alias, key, PASSWORD, chain);
        return keystore;
    }
}
