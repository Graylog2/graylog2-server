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
import org.bouncycastle.asn1.DEROctetString;
import org.bouncycastle.asn1.pkcs.PKCSObjectIdentifiers;
import org.bouncycastle.asn1.x509.Extension;
import org.bouncycastle.asn1.x509.Extensions;
import org.bouncycastle.asn1.x509.GeneralName;
import org.bouncycastle.asn1.x509.GeneralNames;
import org.bouncycastle.openssl.jcajce.JcaPEMWriter;
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder;
import org.bouncycastle.pkcs.PKCS10CertificationRequest;
import org.bouncycastle.pkcs.jcajce.JcaPKCS10CertificationRequestBuilder;
import org.graylog.security.pki.Algorithm;
import org.graylog.security.pki.Csrs;
import org.graylog.security.pki.IssuanceRejectedException;
import org.graylog.security.pki.KeyUtils;
import org.graylog.security.pki.San;
import org.graylog.security.pki.SubjectName;
import org.graylog.security.pki.VerifiedCsr;
import org.graylog2.shared.SuppressForbidden;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import javax.security.auth.x500.X500Principal;
import java.io.StringWriter;
import java.net.InetAddress;
import java.security.KeyPair;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class NodeSansTest {
    private static final Map<String, InetAddress> DNS = Map.of(
            "dn-1.example.org", InetAddresses.forString("10.0.0.5"),
            "dn-1", InetAddresses.forString("10.0.0.5"),
            "v6.example.org", InetAddresses.forString("2001:db8::17"),
            "localhost", InetAddresses.forString("127.0.0.1"));

    private static final NodeSans NODE_SANS = new NodeSans(name -> Optional.ofNullable(DNS.get(name)));

    private static KeyPair keyPair;

    @BeforeAll
    static void createKey() throws Exception {
        keyPair = KeyUtils.generateKeyPair(Algorithm.ECDSA_P384);
    }

    @Test
    void addsTheResolvedAddressAfterEachDnsNameAndLocalhostAtTheEnd() throws Exception {
        final VerifiedCsr csr = csr(San.dns("dn-1.example.org"), San.dns("unknown.example.org"), San.dns("v6.example.org"));

        assertThat(NODE_SANS.forCsr(csr)).containsExactly(
                San.dns("dn-1.example.org"),
                San.ip("10.0.0.5"),
                San.dns("unknown.example.org"),
                San.dns("v6.example.org"),
                San.ip("2001:db8::17"),
                San.dns("localhost"),
                San.ip("127.0.0.1"),
                San.ip("::1"));
    }

    @Test
    void keepsRequestedAddressesAndEmailNames() throws Exception {
        final VerifiedCsr csr = csr(San.dns("unknown.example.org"), San.ip("192.0.2.7"), San.email("ops@example.org"));

        assertThat(NODE_SANS.forCsr(csr)).startsWith(
                San.dns("unknown.example.org"),
                San.ip("192.0.2.7"),
                San.email("ops@example.org"));
    }

    @Test
    void writesNoNameTwice() throws Exception {
        final VerifiedCsr csr = csr(San.dns("dn-1.example.org"), San.dns("dn-1"), San.ip("10.0.0.5"),
                San.dns("localhost"), San.ip("::1"));

        assertThat(NODE_SANS.forCsr(csr)).containsExactly(
                San.dns("dn-1.example.org"),
                San.ip("10.0.0.5"),
                San.dns("dn-1"),
                San.dns("localhost"),
                San.ip("127.0.0.1"),
                San.ip("::1"));
    }

    @Test
    void csrWithoutNamesGetsNoneNotEvenLocalhost() throws Exception {
        final VerifiedCsr csr = Csrs.parse(Csrs.create(keyPair, SubjectName.cn("dn-1.example.org"), List.of()));

        assertThat(NODE_SANS.forCsr(csr)).isEmpty();
    }

    @Test
    @SuppressForbidden("Builds a CSR with a name the PKI core refuses to write")
    void rejectsACsrWithANonAsciiDnsName() throws Exception {
        // An older Data Node writes its node name into the CSR unchecked.
        final var builder = new JcaPKCS10CertificationRequestBuilder(new X500Principal("CN=dn-1.example.org"), keyPair.getPublic());
        final Extension subjectAltNames = new Extension(Extension.subjectAlternativeName, false,
                new DEROctetString(new GeneralNames(new GeneralName(GeneralName.dNSName, "Knoten-München"))));
        builder.addAttribute(PKCSObjectIdentifiers.pkcs_9_at_extensionRequest, new Extensions(subjectAltNames));
        final PKCS10CertificationRequest request = builder.build(new JcaContentSignerBuilder("SHA384withECDSA").build(keyPair.getPrivate()));
        final StringWriter pem = new StringWriter();
        try (JcaPEMWriter writer = new JcaPEMWriter(pem)) {
            writer.writeObject(request);
        }
        final VerifiedCsr csr = Csrs.parse(pem.toString());

        assertThatThrownBy(() -> NODE_SANS.forCsr(csr))
                .isInstanceOf(IssuanceRejectedException.class)
                .hasMessageContaining("subject alternative name");
    }

    private static VerifiedCsr csr(San... sans) throws Exception {
        return Csrs.parse(Csrs.create(keyPair, SubjectName.cn("dn-1.example.org"), List.of(sans)));
    }
}
