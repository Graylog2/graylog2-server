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
package org.graylog.datanode.configuration;

import com.google.common.eventbus.EventBus;
import org.bouncycastle.asn1.ASN1OctetString;
import org.bouncycastle.asn1.BERTags;
import org.bouncycastle.asn1.x500.style.BCStyle;
import org.bouncycastle.asn1.x509.Extension;
import org.bouncycastle.asn1.x509.Extensions;
import org.bouncycastle.asn1.x509.GeneralName;
import org.bouncycastle.asn1.x509.GeneralNames;
import org.bouncycastle.operator.jcajce.JcaContentVerifierProviderBuilder;
import org.bouncycastle.pkcs.PKCS10CertificationRequest;
import org.graylog.datanode.Configuration;
import org.graylog.datanode.DatanodeTestUtils;
import org.graylog.datanode.opensearch.CsrRequesterImpl;
import org.graylog.security.certutil.cert.CertificateChain;
import org.graylog2.cluster.certificates.CertificateExchange;
import org.graylog2.cluster.certificates.CertificateSigningRequest;
import org.graylog2.plugin.system.SimpleNodeId;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.security.auth.x500.X500Principal;
import java.net.InetAddress;
import java.nio.file.Path;
import java.security.KeyStore;
import java.security.cert.X509Certificate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;

import static org.assertj.core.api.Assertions.assertThat;
import static org.graylog2.shared.utilities.StringUtils.f;

/**
 * Pins what a Data Node puts into its certificate signing request, and the placeholder certificate it starts with.
 * <p>
 * The server copies the request's subject into the node certificate and builds the certificate's subject
 * alternative names from the requested ones. OpenSearch refuses to hot-reload a node certificate whose subject or
 * SANs differ from the one it runs with, so a renewal after an upgrade must ask for the same names, encoded the
 * same way, as before.
 * <p>
 * Do not adapt the expectations in this test to make a change pass.
 */
class DatanodeCertificateCompatibilityTest {
    private static final String HOSTNAME = "dn-1.example.org";
    private static final String NODE_NAME = "my-node-name";

    @TempDir
    static Path tempDir;

    private static DatanodeKeystore datanodeKeystore;
    private static X509Certificate placeholder;

    @BeforeAll
    static void createKeystore() throws Exception {
        datanodeKeystore = new DatanodeKeystore(DatanodeTestUtils.tempDirectories(tempDir), "foobar", new EventBus());
        final KeyStore keystore = datanodeKeystore.initWithSelfSignedCertificate();
        placeholder = (X509Certificate) keystore.getCertificate(DatanodeKeystore.DATANODE_KEY_ALIAS);
    }

    @Test
    void placeholderIsSelfSignedForDatanode() throws Exception {
        assertThat(placeholder.getSubjectX500Principal().getName()).isEqualTo("CN=datanode");
        // This equality is how the Data Node tells its placeholder from a signed certificate.
        assertThat(placeholder.getIssuerX500Principal()).isEqualTo(placeholder.getSubjectX500Principal());
        assertThat(datanodeKeystore.hasSignedCertificate()).isFalse();
        placeholder.verify(placeholder.getPublicKey());
    }

    @Test
    void placeholderHasNoSansAndIsNoCa() throws Exception {
        assertThat(placeholder.getSubjectAlternativeNames()).isNull();
        assertThat(placeholder.getBasicConstraints()).isEqualTo(-1);
    }

    @Test
    void csrSubjectIsTheHostnameAsCommonName() throws Exception {
        final PKCS10CertificationRequest csr = datanodeKeystore.createCertificateSigningRequest(HOSTNAME, List.of());

        assertThat(csr.getSubject().toString()).isEqualTo(f("CN=%s", HOSTNAME));
        assertThat(csr.getSubject().getEncoded())
                .as("subject bytes, including the string type of the common name")
                .isEqualTo(new X500Principal(f("CN=%s", HOSTNAME)).getEncoded());
        assertThat(commonNameStringType(csr)).isEqualTo(BERTags.PRINTABLE_STRING);
    }

    @Test
    void csrSubjectWithUnderscoreIsUtf8() throws Exception {
        // An underscore is not in the PrintableString alphabet, so such a hostname has always been UTF-8.
        final String hostname = "data_node_1";

        final PKCS10CertificationRequest csr = datanodeKeystore.createCertificateSigningRequest(hostname, List.of());

        assertThat(csr.getSubject().toString()).isEqualTo(f("CN=%s", hostname));
        assertThat(csr.getSubject().getEncoded()).isEqualTo(new X500Principal(f("CN=%s", hostname)).getEncoded());
        assertThat(commonNameStringType(csr)).isEqualTo(BERTags.UTF8_STRING);
    }

    @Test
    void csrIsForTheKeystoreKeyAndProvesPossession() throws Exception {
        final PKCS10CertificationRequest csr = datanodeKeystore.createCertificateSigningRequest(HOSTNAME, List.of());

        assertThat(csr.getSubjectPublicKeyInfo().getEncoded()).isEqualTo(placeholder.getPublicKey().getEncoded());
        assertThat(csr.isSignatureValid(new JcaContentVerifierProviderBuilder().build(csr.getSubjectPublicKeyInfo()))).isTrue();
    }

    @Test
    void csrSansStartWithTheHostnameAndKeepTheGivenOrder() throws Exception {
        final PKCS10CertificationRequest csr = datanodeKeystore.createCertificateSigningRequest(HOSTNAME,
                List.of(NODE_NAME, HOSTNAME, "10.100.100.93", "2001:db8::17", "Data Node 1"));

        assertThat(requestedSans(csr)).containsExactly(
                f("DNS:%s", HOSTNAME),
                f("DNS:%s", NODE_NAME),
                "IP:10.100.100.93",
                "IP:2001:db8:0:0:0:0:0:17",
                "DNS:Data Node 1");
    }

    @Test
    void csrWithoutAlternativeNamesStillAsksForTheHostname() throws Exception {
        final PKCS10CertificationRequest csr = datanodeKeystore.createCertificateSigningRequest(HOSTNAME, List.of());

        assertThat(requestedSans(csr)).containsExactly(f("DNS:%s", HOSTNAME));
    }

    @Test
    void requesterAsksForHostnameNodeNameAndPublishHost(@TempDir Path configDir) throws Exception {
        final Configuration configuration = DatanodeTestUtils.datanodeConfiguration(Map.of(
                "node_name", NODE_NAME,
                "hostname", HOSTNAME,
                "opensearch_network_publish_host", "10.100.100.93"
        ), configDir);

        final PKCS10CertificationRequest csr = requestCsr(configuration);

        assertThat(csr.getSubject().getEncoded()).isEqualTo(new X500Principal(f("CN=%s", HOSTNAME)).getEncoded());
        final List<String> sans = requestedSans(csr);
        assertThat(sans).startsWith(f("DNS:%s", HOSTNAME), f("DNS:%s", NODE_NAME), "IP:10.100.100.93");
        assertOnlyLoopbackNamesFollow(sans, 3);
    }

    @Test
    void requesterWithDefaultsAsksForTheHostnameOnce(@TempDir Path configDir) throws Exception {
        // Without a node name and a publish host, both fall back to the hostname.
        final Configuration configuration = DatanodeTestUtils.datanodeConfiguration(Map.of("hostname", HOSTNAME), configDir);

        final PKCS10CertificationRequest csr = requestCsr(configuration);

        final List<String> sans = requestedSans(csr);
        assertThat(sans).startsWith(f("DNS:%s", HOSTNAME));
        assertOnlyLoopbackNamesFollow(sans, 1);
    }

    /**
     * After the configured names the requester adds what the loopback addresses resolve to on this machine,
     * usually {@code localhost}. Which names that gives depends on the machine, that they are DNS names does not.
     */
    private static void assertOnlyLoopbackNamesFollow(List<String> sans, int configuredNames) {
        assertThat(sans.subList(configuredNames, sans.size()))
                .allSatisfy(san -> assertThat(san).startsWith("DNS:"))
                .doesNotContain(f("DNS:%s", HOSTNAME), f("DNS:%s", NODE_NAME));
    }

    private static PKCS10CertificationRequest requestCsr(Configuration configuration) {
        final List<CertificateSigningRequest> requests = new ArrayList<>();
        new CsrRequesterImpl(configuration, new SimpleNodeId("5ca1ab1e-0000-4000-a000-000000000000"), datanodeKeystore,
                capturingExchange(requests)).triggerCertificateSigningRequest();
        assertThat(requests).hasSize(1);
        return requests.getFirst().request();
    }

    private static int commonNameStringType(PKCS10CertificationRequest csr) throws Exception {
        return csr.getSubject().getRDNs(BCStyle.CN)[0].getFirst().getValue().toASN1Primitive().getEncoded()[0];
    }

    /**
     * @return the requested names in the order the CSR lists them, as {@code DNS:name} and {@code IP:address}
     */
    private static List<String> requestedSans(PKCS10CertificationRequest csr) throws Exception {
        final Extensions extensions = csr.getRequestedExtensions();
        assertThat(extensions).as("requested extensions").isNotNull();
        final GeneralNames names = GeneralNames.fromExtensions(extensions, Extension.subjectAlternativeName);
        assertThat(names).as("requested subject alternative names").isNotNull();
        final List<String> result = new ArrayList<>();
        for (final GeneralName name : names.getNames()) {
            result.add(switch (name.getTagNo()) {
                case GeneralName.dNSName -> f("DNS:%s", name.getName());
                case GeneralName.iPAddress -> f("IP:%s",
                        InetAddress.getByAddress(ASN1OctetString.getInstance(name.getName()).getOctets()).getHostAddress());
                default -> f("OTHER(%d):%s", name.getTagNo(), name.getName());
            });
        }
        return result;
    }

    private static CertificateExchange capturingExchange(List<CertificateSigningRequest> requests) {
        return new CertificateExchange() {
            @Override
            public void requestCertificate(CertificateSigningRequest request) {
                requests.add(request);
            }

            @Override
            public void signPendingCertificateRequests(Function<CertificateSigningRequest, CertificateChain> signingFunction) {
            }

            @Override
            public void pollCertificate(String nodeId, Consumer<CertificateChain> chainConsumer) {
            }
        };
    }
}
