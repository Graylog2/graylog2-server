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
import org.bouncycastle.asn1.x500.X500NameBuilder;
import org.bouncycastle.asn1.x500.style.BCStyle;
import org.bouncycastle.asn1.x509.BasicConstraints;
import org.bouncycastle.asn1.x509.Extension;
import org.bouncycastle.asn1.x509.Extensions;
import org.bouncycastle.asn1.x509.GeneralName;
import org.bouncycastle.asn1.x509.GeneralNames;
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter;
import org.bouncycastle.cert.jcajce.JcaX509v3CertificateBuilder;
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder;
import org.bouncycastle.pkcs.PKCS10CertificationRequest;
import org.bouncycastle.pkcs.jcajce.JcaPKCS10CertificationRequestBuilder;
import org.graylog.security.certutil.cert.CertificateChain;
import org.graylog2.cluster.certificates.CertificateSigningRequest;
import org.graylog2.shared.SuppressForbidden;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import javax.security.auth.x500.X500Principal;
import java.math.BigInteger;
import java.net.InetAddress;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.KeyStore;
import java.security.cert.X509Certificate;
import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assumptions.assumeThat;
import static org.graylog2.shared.utilities.StringUtils.f;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Pins the subject and the subject alternative names of the certificate a Data Node gets from the server.
 * <p>
 * OpenSearch refuses to hot-reload a node certificate whose subject or SANs differ from the one it runs with, so
 * a renewal after an upgrade must produce the same names as before. The CSRs and the CA in this test are built
 * the way Graylog 7.2 builds them, which is what a server meets during and after an upgrade: a CA it created
 * earlier, and requests from Data Nodes that may still run the older version.
 * <p>
 * The SANs are compared as a set. The signer has never written them in a stable order.
 * <p>
 * Do not adapt the expectations in this test to make a change pass. Only {@link #caKeystore()} may change when
 * the classes behind {@link CaKeystore} do.
 */
@SuppressForbidden("Builds the CA and the CSRs of an older Graylog version, which the PKI core does not produce")
class NodeCertificateCompatibilityTest {
    private static final String CA_PASSWORD = "ca-keystore-password";
    private static final Duration LIFETIME = Duration.ofDays(30);

    // Reserved by RFC 2606, so these names never resolve and the signer adds no address for them.
    private static final String HOSTNAME = "dn-1.pin-test.invalid";
    private static final String NODE_NAME = "node-name.pin-test.invalid";

    private static final Set<String> LOCALHOST_SANS = Set.of("DNS:localhost", "IP:127.0.0.1", "IP:0:0:0:0:0:0:0:1");

    private static KeyPair nodeKey;
    private static X509Certificate caCertificate;
    private static KeyStore caKeyStore;

    @BeforeAll
    static void createKeys() throws Exception {
        // RSA 4096 is the only key size Graylog 7.2 generates, for the CA and for Data Nodes.
        final KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(4096);
        nodeKey = generator.generateKeyPair();

        final KeyPair caKey = generator.generateKeyPair();
        caCertificate = legacyCaCertificate(caKey);
        caKeyStore = KeyStore.getInstance("PKCS12");
        caKeyStore.load(null, null);
        caKeyStore.setKeyEntry(CertConstants.CA_KEY_ALIAS, caKey.getPrivate(), CA_PASSWORD.toCharArray(),
                new X509Certificate[]{caCertificate});
    }

    /**
     * The one place that knows how {@link CaKeystore} is put together.
     */
    private static CaKeystore caKeystore() throws Exception {
        final CaPersistenceService persistence = mock(CaPersistenceService.class);
        when(persistence.loadKeyStore()).thenReturn(Optional.of(new CaKeystoreWithPassword(caKeyStore, CA_PASSWORD)));
        return new CaKeystore(persistence);
    }

    @Test
    void subjectIsCopiedFromTheCsrAsEncoded() throws Exception {
        final PKCS10CertificationRequest csr = legacyCsr(HOSTNAME, dns(HOSTNAME));

        final X509Certificate certificate = sign(csr).signedCertificate();

        assertThat(certificate.getSubjectX500Principal().getName()).isEqualTo(f("CN=%s", HOSTNAME));
        assertThat(certificate.getSubjectX500Principal().getEncoded())
                .as("subject bytes, including the string type of the common name")
                .isEqualTo(csr.getSubject().getEncoded())
                .isEqualTo(new X500Principal(f("CN=%s", HOSTNAME)).getEncoded());
    }

    @Test
    void issuerIsTheCaSubjectAsEncoded() throws Exception {
        final X509Certificate certificate = sign(legacyCsr(HOSTNAME, dns(HOSTNAME))).signedCertificate();

        assertThat(certificate.getIssuerX500Principal().getEncoded())
                .isEqualTo(caCertificate.getSubjectX500Principal().getEncoded());
    }

    @Test
    void chainHoldsTheCaCertificate() throws Exception {
        final CertificateChain chain = sign(legacyCsr(HOSTNAME, dns(HOSTNAME)));

        assertThat(chain.caCertificates()).containsExactly(caCertificate);
        chain.signedCertificate().verify(caCertificate.getPublicKey());
    }

    @Test
    void sansAreTheRequestedNamesPlusLocalhost() throws Exception {
        // What CsrRequesterImpl asks for: the hostname as subject and first name, then the node name and the
        // publish host, here an IP address.
        final PKCS10CertificationRequest csr = legacyCsr(HOSTNAME, dns(HOSTNAME), dns(NODE_NAME), ip("10.100.100.93"));

        final X509Certificate certificate = sign(csr).signedCertificate();

        assertThat(sans(certificate)).containsExactlyInAnyOrder(
                f("DNS:%s", HOSTNAME),
                f("DNS:%s", NODE_NAME),
                "IP:10.100.100.93",
                "DNS:localhost",
                "IP:127.0.0.1",
                "IP:0:0:0:0:0:0:0:1");
    }

    @Test
    void ipv6AddressIsKept() throws Exception {
        final PKCS10CertificationRequest csr = legacyCsr(HOSTNAME, dns(HOSTNAME), ip("2001:db8::17"));

        final X509Certificate certificate = sign(csr).signedCertificate();

        assertThat(sans(certificate)).contains("IP:2001:db8:0:0:0:0:0:17");
    }

    @Test
    void localhostEntriesAreNotDuplicated() throws Exception {
        // CsrRequesterImpl adds the reverse lookup of the loopback addresses, which is usually "localhost".
        final PKCS10CertificationRequest csr = legacyCsr(HOSTNAME, dns(HOSTNAME), dns("localhost"), ip("127.0.0.1"));

        final X509Certificate certificate = sign(csr).signedCertificate();

        assertThat(sans(certificate)).containsExactlyInAnyOrder(
                f("DNS:%s", HOSTNAME),
                "DNS:localhost",
                "IP:127.0.0.1",
                "IP:0:0:0:0:0:0:0:1");
    }

    /**
     * A node name is free text from the configuration and ends up as a DNS name, whatever it looks like.
     */
    @ParameterizedTest
    @ValueSource(strings = {"datanode-1", "data_node_1", "Data Node 1", "DataNode.Example.ORG"})
    void nodeNameIsKeptAsWritten(String nodeName) throws Exception {
        final PKCS10CertificationRequest csr = legacyCsr(HOSTNAME, dns(HOSTNAME), dns(nodeName));

        final X509Certificate certificate = sign(csr).signedCertificate();

        assertThat(sans(certificate)).contains(f("DNS:%s", HOSTNAME), f("DNS:%s", nodeName));
    }

    @ParameterizedTest
    @ValueSource(strings = {"datanode", "data_node_1", "dn-1.example.org", "DN-1.Example.ORG"})
    void subjectKeepsTheHostnameAsWritten(String hostname) throws Exception {
        final PKCS10CertificationRequest csr = legacyCsr(hostname, dns(hostname));

        final X509Certificate certificate = sign(csr).signedCertificate();

        assertThat(certificate.getSubjectX500Principal().getName()).isEqualTo(f("CN=%s", hostname));
        assertThat(certificate.getSubjectX500Principal().getEncoded()).isEqualTo(csr.getSubject().getEncoded());
    }

    /**
     * The signer resolves every requested DNS name on the server and adds the address it finds. This machine's
     * own name is the only one a test can count on to resolve.
     */
    @Test
    void resolvableNameGetsItsAddressAdded() throws Exception {
        final String localName;
        final String localAddress;
        try {
            localName = InetAddress.getLocalHost().getHostName();
            localAddress = InetAddress.getByName(localName).getHostAddress();
        } catch (Exception e) {
            assumeThat(e).as("this machine's name resolves").isNull();
            return;
        }
        assumeThat(InetAddresses.isInetAddress(localName)).as("this machine has a name, not only an address").isFalse();

        final PKCS10CertificationRequest csr = legacyCsr(localName, dns(localName));

        final X509Certificate certificate = sign(csr).signedCertificate();

        final Set<String> expected = new HashSet<>(LOCALHOST_SANS);
        expected.add(f("DNS:%s", localName));
        expected.add(f("IP:%s", localAddress));
        assertThat(sans(certificate)).containsExactlyInAnyOrderElementsOf(expected);
    }

    private static CertificateChain sign(PKCS10CertificationRequest csr) throws Exception {
        return caKeystore().signCertificateRequest(new CertificateSigningRequest("5ca1ab1e-0000-4000-a000-000000000000", csr), LIFETIME);
    }

    /**
     * @return the certificate's DNS and IP names as {@code DNS:name} and {@code IP:address}, the address in the
     * JDK's long form
     */
    private static Set<String> sans(X509Certificate certificate) throws Exception {
        final Collection<List<?>> names = certificate.getSubjectAlternativeNames();
        assertThat(names).as("subject alternative names").isNotNull();
        final List<String> all = names.stream()
                .map(name -> switch ((Integer) name.get(0)) {
                    case GeneralName.dNSName -> f("DNS:%s", name.get(1));
                    case GeneralName.iPAddress -> f("IP:%s", name.get(1));
                    default -> f("OTHER(%s):%s", name.get(0), name.get(1));
                })
                .toList();
        final Set<String> unique = all.stream().collect(Collectors.toSet());
        assertThat(all).as("no name is written twice").hasSameSizeAs(unique);
        return unique;
    }

    private static GeneralName dns(String name) {
        return new GeneralName(GeneralName.dNSName, name);
    }

    private static GeneralName ip(String address) {
        return new GeneralName(GeneralName.iPAddress, address);
    }

    /**
     * A CSR as the Data Node of Graylog 7.2 writes it: the subject from the string {@code CN=<hostname>}, the
     * names in one extension request, signed with SHA256withRSA.
     */
    private static PKCS10CertificationRequest legacyCsr(String hostname, GeneralName... names) throws Exception {
        final var builder = new JcaPKCS10CertificationRequestBuilder(new X500Principal(f("CN=%s", hostname)), nodeKey.getPublic());
        final Extension subjectAltNames = new Extension(Extension.subjectAlternativeName, false,
                new DEROctetString(new GeneralNames(names)));
        builder.addAttribute(PKCSObjectIdentifiers.pkcs_9_at_extensionRequest, new Extensions(subjectAltNames));
        return builder.build(new JcaContentSignerBuilder("SHA256withRSA").build(nodeKey.getPrivate()));
    }

    /**
     * A CA certificate as Graylog 7.2 generates it: only basic constraints, no key usage, no key identifiers.
     */
    private static X509Certificate legacyCaCertificate(KeyPair caKey) throws Exception {
        final var name = new X500NameBuilder(BCStyle.INSTANCE).addRDN(BCStyle.CN, "Graylog CA").build();
        final Instant now = Instant.now();
        final var builder = new JcaX509v3CertificateBuilder(name, BigInteger.valueOf(now.toEpochMilli()),
                Date.from(now.minus(Duration.ofDays(1))), Date.from(now.plus(Duration.ofDays(3650))), name, caKey.getPublic());
        builder.addExtension(Extension.basicConstraints, true, new BasicConstraints(true));
        return new JcaX509CertificateConverter().getCertificate(
                builder.build(new JcaContentSignerBuilder("SHA256withRSA").build(caKey.getPrivate())));
    }
}
