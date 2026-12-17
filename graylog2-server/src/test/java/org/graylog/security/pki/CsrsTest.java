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

import org.bouncycastle.asn1.ASN1ObjectIdentifier;
import org.bouncycastle.asn1.DERUTF8String;
import org.bouncycastle.asn1.pkcs.PKCSObjectIdentifiers;
import org.bouncycastle.asn1.x509.ExtensionsGenerator;
import org.bouncycastle.openssl.jcajce.JcaPEMWriter;
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder;
import org.bouncycastle.pkcs.PKCS10CertificationRequestBuilder;
import org.bouncycastle.pkcs.jcajce.JcaPKCS10CertificationRequestBuilder;
import org.graylog2.shared.SuppressForbidden;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import javax.naming.ldap.LdapName;
import java.io.IOException;
import java.io.StringWriter;
import java.security.KeyPair;
import java.security.cert.CertificateException;
import java.util.Base64;
import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SuppressForbidden("Builds test certificates and requests the PKI core does not issue")
class CsrsTest {
    private static final String REKEY_PROOF_OID = "1.3.6.1.4.1.55507.1.1";

    static Stream<Algorithm> algorithms() {
        return Stream.of(Algorithm.ED25519, Algorithm.RSA_3072, Algorithm.ECDSA_P256, Algorithm.ECDSA_P384);
    }

    @ParameterizedTest
    @MethodSource("algorithms")
    void createdCsrParsesAndVerifies(Algorithm algorithm) throws Exception {
        final KeyPair keyPair = PkiTestSupport.keyPair(algorithm);
        final SubjectName subject = SubjectName.cn("node-1").o("Graylog");
        final List<San> sans = List.of(San.dns("node-1.example.org"), San.ip("10.0.0.5"), San.ip("::1"), San.email("ops@example.org"));

        final VerifiedCsr csr = Csrs.parse(Csrs.create(keyPair, subject, sans));

        assertThat(csr.algorithm()).isEqualTo(algorithm);
        assertThat(csr.publicKey().getEncoded()).isEqualTo(keyPair.getPublic().getEncoded());
        assertThat(csr.subject()).isEqualTo(subject);
        assertThat(csr.requestedSans()).containsExactlyElementsOf(sans);
    }

    @Test
    void csrWithoutSansRequestsNone() throws Exception {
        final VerifiedCsr csr = Csrs.parse(Csrs.create(PkiTestSupport.keyPair(Algorithm.ED25519), SubjectName.cn("agent-1"), List.of()));

        assertThat(csr.requestedSans()).isEmpty();
        assertThat(csr.requestedExtension(REKEY_PROOF_OID)).isEmpty();
    }

    @Test
    void subjectValuesAreEscapedNotInterpreted() throws Exception {
        final SubjectName subject = SubjectName.cn("evil, CN=graylog-admin");

        final VerifiedCsr csr = Csrs.parse(Csrs.create(PkiTestSupport.keyPair(Algorithm.ED25519), subject, List.of()));

        assertThat(csr.subject().commonName()).contains("evil, CN=graylog-admin");
        assertThat(new LdapName(csr.subject().toPrincipal().getName()).getRdns()).as("one RDN, not two").hasSize(1);
    }

    @Test
    void rejectsACsrWhoseSignatureWasTamperedWith() throws Exception {
        final String pem = Csrs.create(PkiTestSupport.keyPair(Algorithm.ED25519), SubjectName.cn("agent-1"), List.of());
        final String body = pem.lines().filter(line -> !line.startsWith("-----")).reduce("", String::concat);
        final byte[] der = Base64.getDecoder().decode(body);
        der[der.length - 1] ^= 0x01;
        final String tampered = "-----BEGIN CERTIFICATE REQUEST-----\n"
                + Base64.getMimeEncoder(64, new byte[]{'\n'}).encodeToString(der)
                + "\n-----END CERTIFICATE REQUEST-----\n";

        assertThatThrownBy(() -> Csrs.parse(tampered)).isInstanceOf(CertificateException.class);
    }

    @ParameterizedTest
    @MethodSource("algorithms")
    void derCsrParsesAndVerifies(Algorithm algorithm) throws Exception {
        final KeyPair keyPair = PkiTestSupport.keyPair(algorithm);
        final List<San> sans = List.of(San.dns("node-1.example.org"), San.ip("10.0.0.5"));

        final VerifiedCsr csr = Csrs.parseDer(Csrs.createDer(keyPair, SubjectName.cn("node-1"), sans));

        assertThat(csr.algorithm()).isEqualTo(algorithm);
        assertThat(csr.publicKey()).isEqualTo(keyPair.getPublic());
        assertThat(csr.requestedSans()).containsExactlyElementsOf(sans);
    }

    @Test
    void rejectsADerCsrWhoseSignatureWasTamperedWith() {
        final byte[] der = Csrs.createDer(PkiTestSupport.keyPair(Algorithm.ECDSA_P384), SubjectName.cn("node-1"), List.of());
        der[der.length - 1] ^= 0x01;

        assertThatThrownBy(() -> Csrs.parseDer(der)).isInstanceOf(CertificateException.class);
    }

    @Test
    void rejectsBytesThatAreNotACsr() {
        assertThatThrownBy(() -> Csrs.parseDer(new byte[]{0x01, 0x02, 0x03})).isInstanceOf(IOException.class);
    }

    @Test
    void rejectsPemThatIsNotACsr() {
        final String certificatePem = assertDoesNotThrowAndGet();

        assertThatThrownBy(() -> Csrs.parse(certificatePem)).isInstanceOf(CertificateException.class);
    }

    private static String assertDoesNotThrowAndGet() {
        try {
            return PemUtils.toPem(PkiTestSupport.root(Algorithm.ED25519).certificate());
        } catch (Exception e) {
            throw new AssertionError(e);
        }
    }

    @Test
    void exposesARequestedExtensionByOid() throws Exception {
        final KeyPair keyPair = PkiTestSupport.keyPair(Algorithm.ED25519);
        final ExtensionsGenerator extensions = new ExtensionsGenerator();
        extensions.addExtension(new ASN1ObjectIdentifier(REKEY_PROOF_OID), false, new DERUTF8String("proof"));
        final PKCS10CertificationRequestBuilder builder =
                new JcaPKCS10CertificationRequestBuilder(SubjectName.cn("agent-1").toX500Name(), keyPair.getPublic());
        builder.addAttribute(PKCSObjectIdentifiers.pkcs_9_at_extensionRequest, extensions.generate());
        final StringWriter writer = new StringWriter();
        try (JcaPEMWriter pemWriter = new JcaPEMWriter(writer)) {
            pemWriter.writeObject(builder.build(new JcaContentSignerBuilder("Ed25519").setProvider("BC").build(keyPair.getPrivate())));
        }

        final VerifiedCsr csr = Csrs.parse(writer.toString());

        assertThat(csr.requestedExtension(REKEY_PROOF_OID)).contains(new DERUTF8String("proof").getEncoded());
        assertThat(csr.requestedExtension("1.2.3.4")).isEmpty();
        assertThat(csr.requestedSans()).isEmpty();
    }
}
