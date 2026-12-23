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

import org.bouncycastle.asn1.DERUTF8String;
import org.bouncycastle.asn1.DERUniversalString;
import org.bouncycastle.asn1.x500.X500NameBuilder;
import org.bouncycastle.asn1.x500.style.BCStyle;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.nio.charset.Charset;
import java.security.KeyPair;
import java.security.cert.X509Certificate;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import javax.security.auth.x500.X500Principal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.graylog.security.pki.PkiTestSupport.CLOCK;
import static org.graylog.security.pki.PkiTestSupport.NOW;

/**
 * Runs every profile against every issuer algorithm and asserts the complete certificate. Each issued chain must
 * also pass the JDK's PKIX implementation, which is independent of the BouncyCastle code that built it.
 */
class CertificateIssuerTest {
    private static final String OID_BASIC_CONSTRAINTS = "2.5.29.19";
    private static final String OID_KEY_USAGE = "2.5.29.15";
    private static final String OID_EXTENDED_KEY_USAGE = "2.5.29.37";
    private static final String OID_SUBJECT_KEY_IDENTIFIER = "2.5.29.14";
    private static final String OID_AUTHORITY_KEY_IDENTIFIER = "2.5.29.35";
    private static final String OID_SUBJECT_ALT_NAME = "2.5.29.17";
    private static final String OID_SERVER_AUTH = "1.3.6.1.5.5.7.3.1";
    private static final String OID_CLIENT_AUTH = "1.3.6.1.5.5.7.3.2";

    private static final int KU_DIGITAL_SIGNATURE = 0;
    private static final int KU_KEY_ENCIPHERMENT = 2;
    private static final int KU_KEY_CERT_SIGN = 5;
    private static final int KU_CRL_SIGN = 6;

    private static final Duration LIFETIME = Duration.ofDays(30);
    private static final List<San> NODE_SANS = List.of(San.dns("node-1.example.org"), San.ip("10.0.0.5"));

    // Stand-ins for the profiles their owners define: Data Node profiles in certutil, Collector profiles in collectors.
    private static final IssuanceProfile NODE = IssuanceProfile.builder("node")
            .subjectKeys(AllowedKeys.rsaAtLeast(3072).or(AllowedKeys.of(Algorithms.ECDSA_P384)))
            .usage(Usage.TLS_SERVER_AND_CLIENT)
            .subject(SubjectPolicy.fromCsr())
            .sans(SanPolicy.FROM_REQUEST)
            .lifetime(Duration.ofDays(1), Duration.ofDays(5 * 365))
            .reservedCommonNames("graylog-admin")
            .build();
    private static final IssuanceProfile AGENT = IssuanceProfile.builder("agent")
            .subjectKeys(AllowedKeys.of(Algorithms.ED25519))
            .usage(Usage.TLS_CLIENT)
            .subject(SubjectPolicy.fromRequest())
            .build();
    private static final IssuanceProfile CLIENT = IssuanceProfile.builder("client")
            .generatedKey(Algorithms.RSA_3072)
            .usage(Usage.TLS_CLIENT)
            .subject(SubjectPolicy.fromRequest())
            .lifetime(Duration.ofHours(1), Duration.ofDays(5 * 365))
            .reservedCommonNames("graylog-admin")
            .build();
    private static final IssuanceProfile ADMIN = IssuanceProfile.builder("admin")
            .generatedKey(Algorithms.ECDSA_P384)
            .usage(Usage.TLS_CLIENT)
            .subject(SubjectPolicy.fixed(SubjectName.cn("graylog-admin")))
            .lifetime(Duration.ofMinutes(15), Duration.ofMinutes(15))
            .build();
    private static final IssuanceProfile SERVER = IssuanceProfile.builder("server")
            .generatedKey(Algorithms.ED25519)
            .usage(Usage.TLS_SERVER)
            .subject(SubjectPolicy.fromRequest())
            .sans(SanPolicy.FROM_REQUEST)
            .build();
    private static final IssuanceProfile RSA_SERVER = IssuanceProfile.builder("rsa-server")
            .generatedKey(Algorithms.RSA_3072)
            .usage(Usage.TLS_SERVER)
            .subject(SubjectPolicy.fromRequest())
            .sans(SanPolicy.FROM_REQUEST)
            .build();
    private static final IssuanceProfile SIGNING = IssuanceProfile.builder("signing")
            .generatedKey(Algorithms.ECDSA_P256)
            .usage(Usage.SIGNATURE)
            .subject(SubjectPolicy.fromRequest())
            .build();

    private final CertificateIssuer issuer = new CertificateIssuer(CLOCK);

    static Stream<Algorithm> issuerAlgorithms() {
        return Stream.of(Algorithms.ED25519, Algorithms.RSA_3072, Algorithms.ECDSA_P256, Algorithms.ECDSA_P384);
    }

    static Stream<Arguments> csrCases() {
        return issuerAlgorithms().flatMap(issuerAlgorithm -> Stream.of(
                Arguments.of(issuerAlgorithm, NODE, Algorithms.RSA_3072),
                Arguments.of(issuerAlgorithm, NODE, Algorithms.ECDSA_P384),
                Arguments.of(issuerAlgorithm, AGENT, Algorithms.ED25519)));
    }

    static Stream<Arguments> generatedCases() {
        return issuerAlgorithms().flatMap(issuerAlgorithm ->
                Stream.of(CLIENT, ADMIN, SERVER, RSA_SERVER, SIGNING).map(profile -> Arguments.of(issuerAlgorithm, profile)));
    }

    private static IssuanceRequest requestFor(IssuanceProfile profile) {
        final Duration lifetime = profile == ADMIN ? Duration.ofMinutes(15) : LIFETIME;
        final SubjectName subject = switch (profile.subject()) {
            case SubjectPolicy.FromRequest ignored -> SubjectName.cn("subject-1").o("Graylog");
            case SubjectPolicy.FromCsr ignored -> null;
            case SubjectPolicy.Fixed ignored -> null;
        };
        final List<San> sans = profile.sans() == SanPolicy.FROM_REQUEST ? NODE_SANS : List.of();
        return new IssuanceRequest(subject, sans, lifetime);
    }

    @ParameterizedTest(name = "{1} with a {2} key, signed by {0}")
    @MethodSource("csrCases")
    void issuesFromCsr(Algorithm issuerAlgorithm, IssuanceProfile profile, Algorithm subjectAlgorithm) throws Exception {
        final GeneratedCertificate root = PkiTestSupport.root(issuerAlgorithm);
        final KeyPair keyPair = PkiTestSupport.keyPair(subjectAlgorithm);
        final VerifiedCsr csr = VerifiedCsr.of(Csrs.create(keyPair, SubjectName.cn("node-1"), List.of()));
        final IssuanceRequest request = requestFor(profile);

        final X509Certificate certificate = issuer.issue(profile, root.asIssuer(), csr, request);

        assertThat(certificate.getPublicKey().getEncoded()).isEqualTo(keyPair.getPublic().getEncoded());
        assertEndEntity(certificate, root.certificate(), profile.usage(), subjectAlgorithm, request.lifetime());
    }

    @ParameterizedTest(name = "{1}, signed by {0}")
    @MethodSource("generatedCases")
    void issuesWithGeneratedKey(Algorithm issuerAlgorithm, IssuanceProfile profile) {
        final GeneratedCertificate root = PkiTestSupport.root(issuerAlgorithm);
        final IssuanceRequest request = requestFor(profile);

        final GeneratedCertificate generated = issuer.issue(profile, root.asIssuer(), request);

        assertThat(Algorithm.of(generated.certificate().getPublicKey())).isEqualTo(profile.generatedKey());
        assertThat(KeyUtils.matches(generated.privateKey(), generated.certificate().getPublicKey())).isTrue();
        assertThat(generated.chain()).containsExactly(root.certificate());
        assertEndEntity(generated.certificate(), root.certificate(), profile.usage(), profile.generatedKey(), request.lifetime());
    }

    private static void assertEndEntity(X509Certificate certificate, X509Certificate issuerCertificate, Usage usage,
                                        Algorithm subjectAlgorithm, Duration lifetime) {
        assertThat(certificate.getVersion()).isEqualTo(3);
        assertThat(certificate.getSerialNumber().signum()).isPositive();
        assertThat(certificate.getSerialNumber().bitLength()).isBetween(64, 128);

        assertThat(certificate.getBasicConstraints()).as("not a CA").isEqualTo(-1);
        assertThat(certificate.getCriticalExtensionOIDs()).containsExactlyInAnyOrder(OID_BASIC_CONSTRAINTS, OID_KEY_USAGE);
        assertThat(certificate.getNonCriticalExtensionOIDs()).contains(OID_SUBJECT_KEY_IDENTIFIER, OID_AUTHORITY_KEY_IDENTIFIER);

        final boolean server = usage == Usage.TLS_SERVER || usage == Usage.TLS_SERVER_AND_CLIENT;
        final List<Integer> expectedKeyUsage = new ArrayList<>(List.of(KU_DIGITAL_SIGNATURE));
        if (server && subjectAlgorithm instanceof Rsa) {
            expectedKeyUsage.add(KU_KEY_ENCIPHERMENT);
        }
        assertThat(setBits(certificate.getKeyUsage())).containsExactlyElementsOf(expectedKeyUsage);

        try {
            switch (usage) {
                case TLS_SERVER -> assertThat(certificate.getExtendedKeyUsage()).containsExactly(OID_SERVER_AUTH);
                case TLS_CLIENT -> assertThat(certificate.getExtendedKeyUsage()).containsExactly(OID_CLIENT_AUTH);
                case TLS_SERVER_AND_CLIENT ->
                        assertThat(certificate.getExtendedKeyUsage()).containsExactly(OID_SERVER_AUTH, OID_CLIENT_AUTH);
                case SIGNATURE -> assertThat(certificate.getNonCriticalExtensionOIDs()).doesNotContain(OID_EXTENDED_KEY_USAGE);
            }
        } catch (Exception e) {
            throw new AssertionError(e);
        }

        assertThat(PemUtils.extractAuthorityKeyIdentifier(certificate))
                .isEqualTo(PemUtils.extractSubjectKeyIdentifier(issuerCertificate));
        assertThat(certificate.getIssuerX500Principal().getEncoded())
                .as("issuer name is the issuer's subject, byte for byte")
                .isEqualTo(issuerCertificate.getSubjectX500Principal().getEncoded());
        assertThat(certificate.getSigAlgOID())
                .as("signature scheme follows from the issuer's key")
                .isEqualTo(signatureOid(Algorithm.of(issuerCertificate.getPublicKey())));

        assertThat(certificate.getNotBefore().toInstant()).isEqualTo(NOW.minus(CertificateIssuer.BACKDATE));
        assertThat(certificate.getNotAfter().toInstant()).isEqualTo(NOW.plus(lifetime));

        assertThatCode(() -> ChainValidator.validatePath(certificate, List.of(), Set.of(issuerCertificate), NOW))
                .as("JDK PKIX validation")
                .doesNotThrowAnyException();
    }

    private static List<Integer> setBits(boolean[] keyUsage) {
        final List<Integer> bits = new ArrayList<>();
        for (int i = 0; i < keyUsage.length; i++) {
            if (keyUsage[i]) {
                bits.add(i);
            }
        }
        return bits;
    }

    private static String signatureOid(Algorithm issuerAlgorithm) {
        return switch (issuerAlgorithm) {
            case Rsa ignored -> "1.2.840.113549.1.1.12"; // sha384WithRSAEncryption
            case Ecdsa ecdsa -> ecdsa == Ecdsa.P384 ? "1.2.840.10045.4.3.3" : "1.2.840.10045.4.3.2";
            case EdDsa ignored -> "1.3.101.112";
        };
    }

    private VerifiedCsr csr(Algorithm algorithm, SubjectName subject) throws Exception {
        return VerifiedCsr.of(Csrs.create(PkiTestSupport.keyPair(algorithm), subject, List.of()));
    }

    private static Issuer rootIssuer() {
        return PkiTestSupport.root(Algorithms.ED25519).asIssuer();
    }

    // --- subject ---

    @Test
    void copiesTheCsrSubjectByteForByte() throws Exception {
        final SubjectName subject = SubjectName.cn("node, with a comma").o("Example \"Org\"");
        final VerifiedCsr csr = csr(Algorithms.ECDSA_P384, subject);

        final X509Certificate certificate = issuer.issue(NODE, rootIssuer(), csr, IssuanceRequest.of(NODE_SANS, LIFETIME));

        assertThat(certificate.getSubjectX500Principal().getEncoded()).isEqualTo(subject.toPrincipal().getEncoded());
    }

    @Test
    void ignoresTheCsrSubjectWhenTheProfileTakesItFromTheRequest() throws Exception {
        final VerifiedCsr csr = csr(Algorithms.ED25519, SubjectName.cn("what-the-agent-claims"));

        final X509Certificate certificate = issuer.issue(AGENT, rootIssuer(), csr,
                IssuanceRequest.of(SubjectName.cn("instance-uid").o("Graylog"), LIFETIME));

        assertThat(SubjectName.of(certificate.getSubjectX500Principal()).commonName()).contains("instance-uid");
    }

    @Test
    void rejectsAReservedNameFromACsr() throws Exception {
        for (final String name : List.of("graylog-admin", "GRAYLOG-Admin")) {
            final VerifiedCsr csr = csr(Algorithms.ECDSA_P384, SubjectName.cn(name));

            assertThatThrownBy(() -> issuer.issue(NODE, rootIssuer(), csr, IssuanceRequest.of(NODE_SANS, LIFETIME)))
                    .isInstanceOf(IssuanceRejectedException.class)
                    .hasMessageContaining("reserved name")
                    .hasMessageContaining("node");
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "CN=harmless, CN=graylog-admin",
            "CN=graylog-admin, CN=harmless",
            "OU=x+CN=graylog-admin",
            "CN=harmless+CN=graylog-admin",
            "CN=node-1+OU=x"})
    void rejectsACsrSubjectThatDoesNotHaveExactlyOnePlainCommonName(String dn) throws Exception {
        final VerifiedCsr csr = csr(Algorithms.ECDSA_P384, SubjectName.of(new X500Principal(dn)));

        assertThatThrownBy(() -> issuer.issue(NODE, rootIssuer(), csr, IssuanceRequest.of(NODE_SANS, LIFETIME)))
                .isInstanceOf(IssuanceRejectedException.class)
                .hasMessageContaining("exactly one common name")
                .hasMessageContaining("node");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "O=Example"})
    void rejectsACsrSubjectWithoutACommonName(String dn) throws Exception {
        final VerifiedCsr csr = csr(Algorithms.ECDSA_P384, SubjectName.of(new X500Principal(dn)));

        assertThatThrownBy(() -> issuer.issue(NODE, rootIssuer(), csr, IssuanceRequest.of(NODE_SANS, LIFETIME)))
                .isInstanceOf(IssuanceRejectedException.class)
                .hasMessageContaining("exactly one common name");
    }

    @Test
    void rejectsAReservedNameWithSurroundingWhitespace() throws Exception {
        final VerifiedCsr csr = csr(Algorithms.ECDSA_P384, SubjectName.cn(" graylog-admin "));

        assertThatThrownBy(() -> issuer.issue(NODE, rootIssuer(), csr, IssuanceRequest.of(NODE_SANS, LIFETIME)))
                .isInstanceOf(IssuanceRejectedException.class)
                .hasMessageContaining("reserved name");
    }

    // OpenSearch upper-cases names and drops surrounding quotes before it compares them with its admin DN.
    @ParameterizedTest
    @ValueSource(strings = {"graylog-adm\u0131n", "\"graylog-admin\"", "\" graylog-admin \""})
    void rejectsANameThatReadersTakeForTheReservedOne(String commonName) throws Exception {
        final VerifiedCsr csr = csr(Algorithms.ECDSA_P384, SubjectName.cn(commonName));

        assertThatThrownBy(() -> issuer.issue(NODE, rootIssuer(), csr, IssuanceRequest.of(NODE_SANS, LIFETIME)))
                .isInstanceOf(IssuanceRejectedException.class)
                .hasMessageContaining("reserved name");
        assertThatThrownBy(() -> issuer.issue(CLIENT, rootIssuer(), IssuanceRequest.of(SubjectName.cn(commonName), LIFETIME)))
                .isInstanceOf(IssuanceRejectedException.class)
                .hasMessageContaining("reserved name");
    }

    @Test
    void rejectsACsrWhoseCommonNameUsesAnOutdatedStringType() throws Exception {
        final VerifiedCsr csr = csr(Algorithms.ECDSA_P384, universalStringCn("node-1"));

        assertThatThrownBy(() -> issuer.issue(NODE, rootIssuer(), csr, IssuanceRequest.of(NODE_SANS, LIFETIME)))
                .isInstanceOf(IssuanceRejectedException.class)
                .hasMessageContaining("UTF8String");
    }

    @Test
    void seesAReservedNameInAnOutdatedStringType() {
        final SubjectName subject = universalStringCn("graylog-admin");

        assertThat(subject.commonNames()).containsExactly("graylog-admin");
        assertThatThrownBy(() -> issuer.issue(CLIENT, rootIssuer(), IssuanceRequest.of(subject, LIFETIME)))
                .isInstanceOf(IssuanceRejectedException.class)
                .hasMessageContaining("reserved name");
    }

    @ParameterizedTest
    @ValueSource(strings = {"#0c0d677261796c6f672d61646d696e", "a\\,b", "node+1"})
    void keepsACommonNameExactlyAsGiven(String commonName) {
        assertThat(SubjectName.cn(commonName).commonNames()).containsExactly(commonName);
        assertThat(SubjectName.cn("node-1").o(commonName).toX500Name().getRDNs(BCStyle.O)[0].getFirst().getValue())
                .isEqualTo(new DERUTF8String(commonName));
    }

    private static SubjectName universalStringCn(String commonName) {
        return SubjectName.of(new X500NameBuilder(BCStyle.INSTANCE)
                .addRDN(BCStyle.CN, new DERUniversalString(commonName.getBytes(Charset.forName("UTF-32BE"))))
                .build());
    }

    @ParameterizedTest
    @ValueSource(strings = {"CN=harmless, CN=graylog-admin", "OU=x+CN=graylog-admin"})
    void rejectsAReservedNameAnywhereInARequestedSubject(String dn) {
        final SubjectName subject = SubjectName.of(new X500Principal(dn));

        assertThatThrownBy(() -> issuer.issue(CLIENT, rootIssuer(), IssuanceRequest.of(subject, LIFETIME)))
                .isInstanceOf(IssuanceRejectedException.class)
                .hasMessageContaining("reserved name");
    }

    @Test
    void rejectsAReservedNameFromARequest() {
        assertThatThrownBy(() -> issuer.issue(CLIENT, rootIssuer(), IssuanceRequest.of(SubjectName.cn("graylog-admin"), LIFETIME)))
                .isInstanceOf(IssuanceRejectedException.class)
                .hasMessageContaining("reserved name");
    }

    @Test
    void onlyTheProfileThatFixesAReservedNameIssuesIt() {
        final GeneratedCertificate admin = issuer.issue(ADMIN, rootIssuer(), IssuanceRequest.of(Duration.ofMinutes(15)));

        assertThat(SubjectName.of(admin.certificate().getSubjectX500Principal()).commonName()).contains("graylog-admin");
    }

    @Test
    void rejectsASubjectWhereTheProfileFixesIt() {
        assertThatThrownBy(() -> issuer.issue(ADMIN, rootIssuer(), IssuanceRequest.of(SubjectName.cn("someone-else"), Duration.ofMinutes(15))))
                .isInstanceOf(IssuanceRejectedException.class)
                .hasMessageContaining("fixes the subject");
    }

    @Test
    void rejectsASubjectWhereTheProfileTakesItFromTheCsr() throws Exception {
        final VerifiedCsr csr = csr(Algorithms.ECDSA_P384, SubjectName.cn("node-1"));

        assertThatThrownBy(() -> issuer.issue(NODE, rootIssuer(), csr, IssuanceRequest.of(SubjectName.cn("other"), NODE_SANS, LIFETIME)))
                .isInstanceOf(IssuanceRejectedException.class)
                .hasMessageContaining("from the CSR");
    }

    @Test
    void rejectsAMissingSubject() {
        assertThatThrownBy(() -> issuer.issue(CLIENT, rootIssuer(), IssuanceRequest.of(LIFETIME)))
                .isInstanceOf(IssuanceRejectedException.class)
                .hasMessageContaining("needs a subject");
    }

    // --- keys ---

    @Test
    void rejectsACsrKeyTheProfileDoesNotAllow() throws Exception {
        final VerifiedCsr p256 = csr(Algorithms.ECDSA_P256, SubjectName.cn("node-1"));
        assertThatThrownBy(() -> issuer.issue(NODE, rootIssuer(), p256, IssuanceRequest.of(NODE_SANS, LIFETIME)))
                .isInstanceOf(IssuanceRejectedException.class)
                .hasMessageContaining("ECDSA-P256")
                .hasMessageContaining("RSA of 3072 bits or more, ECDSA-P384");

        final VerifiedCsr rsa = csr(Algorithms.RSA_3072, SubjectName.cn("agent-1"));
        assertThatThrownBy(() -> issuer.issue(AGENT, rootIssuer(), rsa, IssuanceRequest.of(SubjectName.cn("agent-1"), LIFETIME)))
                .isInstanceOf(IssuanceRejectedException.class)
                .hasMessageContaining("Ed25519");
    }

    @Test
    void rejectsGeneratingAKeyForACsrOnlyProfile() {
        assertThatThrownBy(() -> issuer.issue(AGENT, rootIssuer(), IssuanceRequest.of(SubjectName.cn("agent-1"), LIFETIME)))
                .isInstanceOf(IssuanceRejectedException.class)
                .hasMessageContaining("only issues certificates from a CSR");
    }

    @Test
    void rejectsACsrForAProfileThatAcceptsNoKeys() throws Exception {
        final VerifiedCsr csr = csr(Algorithms.ECDSA_P384, SubjectName.cn("client-1"));

        assertThatThrownBy(() -> issuer.issue(CLIENT, rootIssuer(), csr, IssuanceRequest.of(SubjectName.cn("client-1"), LIFETIME)))
                .isInstanceOf(IssuanceRejectedException.class)
                .hasMessageContaining("allowed: none");
    }

    // --- subject alternative names ---

    @Test
    void writesTypedSubjectAlternativeNames() throws Exception {
        final List<San> sans = List.of(San.dns("node-1.example.org"), San.ip("10.0.0.5"), San.ip("::1"), San.email("ops@example.org"));

        final GeneratedCertificate generated = issuer.issue(SERVER, rootIssuer(),
                IssuanceRequest.of(SubjectName.cn("node-1"), sans, LIFETIME));

        assertThat(generated.certificate().getNonCriticalExtensionOIDs()).contains(OID_SUBJECT_ALT_NAME);
        assertThat(generated.certificate().getSubjectAlternativeNames())
                .extracting(entry -> entry.get(0) + ":" + entry.get(1))
                .containsExactly("2:node-1.example.org", "7:10.0.0.5", "7:0:0:0:0:0:0:0:1", "1:ops@example.org");
    }

    @Test
    void anIpAddressCannotBecomeADnsName() {
        assertThatThrownBy(() -> San.dns("10.0.0.5")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> San.dns("::1")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> San.ip("node-1.example.org")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsSubjectAlternativeNamesWhereTheProfileAllowsNone() {
        assertThatThrownBy(() -> issuer.issue(CLIENT, rootIssuer(), IssuanceRequest.of(SubjectName.cn("client-1"), NODE_SANS, LIFETIME)))
                .isInstanceOf(IssuanceRejectedException.class)
                .hasMessageContaining("does not allow subject alternative names");
    }

    @Test
    void rejectsMissingSubjectAlternativeNames() {
        assertThatThrownBy(() -> issuer.issue(SERVER, rootIssuer(), IssuanceRequest.of(SubjectName.cn("node-1"), LIFETIME)))
                .isInstanceOf(IssuanceRejectedException.class)
                .hasMessageContaining("needs subject alternative names");
    }

    @Test
    void certificatesWithoutSubjectAlternativeNamesHaveNoSuchExtension() {
        final GeneratedCertificate generated = issuer.issue(CLIENT, rootIssuer(), IssuanceRequest.of(SubjectName.cn("client-1"), LIFETIME));

        assertThat(generated.certificate().getNonCriticalExtensionOIDs()).doesNotContain(OID_SUBJECT_ALT_NAME);
    }

    // --- validity ---

    @Test
    void rejectsALifetimeOutsideTheProfileRange() {
        for (final Duration lifetime : List.of(Duration.ofMinutes(59), Duration.ofDays(5 * 365 + 1), Duration.ZERO, Duration.ofDays(-1))) {
            assertThatThrownBy(() -> issuer.issue(CLIENT, rootIssuer(), IssuanceRequest.of(SubjectName.cn("client-1"), lifetime)))
                    .isInstanceOf(IssuanceRejectedException.class)
                    .hasMessageContaining("valid for");
        }
    }

    @Test
    void capsTheLifetimeAtTheIssuersExpiry() {
        final GeneratedCertificate shortRoot = issuer.createRootCa(
                CaProfile.unlimited(Algorithms.ED25519, Duration.ofDays(10)), SubjectName.cn("Short Root"));

        final GeneratedCertificate generated = issuer.issue(CLIENT, shortRoot.asIssuer(),
                IssuanceRequest.of(SubjectName.cn("client-1"), Duration.ofDays(30)));

        assertThat(generated.certificate().getNotAfter()).isEqualTo(shortRoot.certificate().getNotAfter());
    }

    @Test
    void neverBackdatesBeforeTheIssuersNotBefore() {
        // The root is valid from NOW - 5 minutes. Two minutes earlier it is already valid, but backdating a
        // certificate by five minutes from there would start it before the root.
        final CertificateIssuer earlier = new CertificateIssuer(Clock.fixed(NOW.minus(Duration.ofMinutes(2)), ZoneOffset.UTC));

        final GeneratedCertificate generated = earlier.issue(CLIENT, rootIssuer(), IssuanceRequest.of(SubjectName.cn("client-1"), LIFETIME));

        assertThat(generated.certificate().getNotBefore()).isEqualTo(rootIssuer().certificate().getNotBefore());
    }

    @Test
    void refusesToSignWithAnExpiredIssuer() {
        final Instant afterExpiry = NOW.plus(PkiTestSupport.CA_VALIDITY).plusSeconds(1);
        final CertificateIssuer later = new CertificateIssuer(Clock.fixed(afterExpiry, ZoneOffset.UTC));

        assertThatThrownBy(() -> later.issue(CLIENT, rootIssuer(), IssuanceRequest.of(SubjectName.cn("client-1"), LIFETIME)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("expired");
    }

    @Test
    void serialNumbersDoNotRepeat() {
        final Set<Object> serials = new HashSet<>();
        for (int i = 0; i < 50; i++) {
            serials.add(issuer.issue(SERVER, rootIssuer(), IssuanceRequest.of(SubjectName.cn("node-1"), NODE_SANS, LIFETIME))
                    .certificate().getSerialNumber());
        }
        assertThat(serials).hasSize(50);
    }

    // --- self-signed ---

    @Test
    void selfSignedCertificateIsNotACa() throws Exception {
        final GeneratedCertificate generated = issuer.selfSigned(SIGNING, IssuanceRequest.of(SubjectName.cn("saml-sp"), Duration.ofDays(3560)));
        final X509Certificate certificate = generated.certificate();

        assertThat(certificate.getBasicConstraints()).isEqualTo(-1);
        assertThat(certificate.getIssuerX500Principal()).isEqualTo(certificate.getSubjectX500Principal());
        assertThat(setBits(certificate.getKeyUsage())).containsExactly(KU_DIGITAL_SIGNATURE);
        assertThat(certificate.getNonCriticalExtensionOIDs())
                .contains(OID_SUBJECT_KEY_IDENTIFIER)
                .doesNotContain(OID_AUTHORITY_KEY_IDENTIFIER, OID_EXTENDED_KEY_USAGE);
        assertThat(generated.chain()).isEmpty();
        assertThatCode(() -> certificate.verify(certificate.getPublicKey())).doesNotThrowAnyException();
        assertThatThrownBy(generated::asIssuer).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("not a CA");
    }

    // --- CAs ---

    @ParameterizedTest
    @MethodSource("issuerAlgorithms")
    void createsARootCa(Algorithm algorithm) {
        final X509Certificate root = PkiTestSupport.root(algorithm).certificate();

        assertThat(root.getBasicConstraints()).as("CA without path length limit").isEqualTo(Integer.MAX_VALUE);
        assertThat(root.getCriticalExtensionOIDs()).containsExactlyInAnyOrder(OID_BASIC_CONSTRAINTS, OID_KEY_USAGE);
        assertThat(setBits(root.getKeyUsage())).containsExactly(KU_KEY_CERT_SIGN, KU_CRL_SIGN);
        assertThat(root.getNonCriticalExtensionOIDs())
                .contains(OID_SUBJECT_KEY_IDENTIFIER)
                .doesNotContain(OID_AUTHORITY_KEY_IDENTIFIER);
        assertThat(root.getIssuerX500Principal()).isEqualTo(root.getSubjectX500Principal());
        assertThat(root.getSigAlgOID()).isEqualTo(signatureOid(algorithm));
        assertThat(root.getNotBefore().toInstant()).isEqualTo(NOW.minus(CertificateIssuer.BACKDATE));
        assertThat(root.getNotAfter().toInstant()).isEqualTo(NOW.plus(PkiTestSupport.CA_VALIDITY));
        assertThatCode(() -> root.verify(root.getPublicKey())).doesNotThrowAnyException();
    }

    @Test
    void anIntermediateCaTakesItsAlgorithmFromItsProfileNotItsIssuer() {
        final GeneratedCertificate root = PkiTestSupport.root(Algorithms.ED25519);

        final GeneratedCertificate intermediate = issuer.createIntermediateCa(
                CaProfile.withPathLength(Algorithms.ECDSA_P384, 0, Duration.ofDays(5 * 365)), root.asIssuer(),
                SubjectName.cn("Signing CA").o("Graylog"));
        final X509Certificate certificate = intermediate.certificate();

        assertThat(Algorithm.of(certificate.getPublicKey())).isEqualTo(Algorithms.ECDSA_P384);
        assertThat(certificate.getSigAlgOID()).isEqualTo(signatureOid(Algorithms.ED25519));
        assertThat(certificate.getBasicConstraints()).as("pathLen").isEqualTo(0);
        assertThat(setBits(certificate.getKeyUsage())).containsExactly(KU_KEY_CERT_SIGN, KU_CRL_SIGN);
        assertThat(PemUtils.extractAuthorityKeyIdentifier(certificate))
                .isEqualTo(PemUtils.extractSubjectKeyIdentifier(root.certificate()));
        assertThat(intermediate.chain()).containsExactly(root.certificate());
    }

    @Test
    void aLeafBelowAnIntermediateCarriesTheWholeChainAndValidatesToTheRoot() {
        final GeneratedCertificate root = PkiTestSupport.root(Algorithms.RSA_3072);
        final GeneratedCertificate intermediate = issuer.createIntermediateCa(
                CaProfile.withPathLength(Algorithms.ECDSA_P384, 0, Duration.ofDays(5 * 365)), root.asIssuer(), SubjectName.cn("Signing CA"));

        final GeneratedCertificate leaf = issuer.issue(SERVER, intermediate.asIssuer(),
                IssuanceRequest.of(SubjectName.cn("node-1"), NODE_SANS, LIFETIME));

        assertThat(leaf.chain()).containsExactly(intermediate.certificate(), root.certificate());
        assertThat(leaf.certificate().getSigAlgOID()).isEqualTo(signatureOid(Algorithms.ECDSA_P384));
        assertThatCode(() -> ChainValidator.validatePath(leaf.certificate(), List.of(intermediate.certificate()),
                Set.of(root.certificate()), NOW)).doesNotThrowAnyException();
    }

    @Test
    void refusesToSignACaBelowAnIssuerWhosePathLengthIsUsedUp() {
        final GeneratedCertificate root = PkiTestSupport.root(Algorithms.ED25519);
        final GeneratedCertificate oneLevel = issuer.createIntermediateCa(
                CaProfile.withPathLength(Algorithms.ED25519, 1, Duration.ofDays(365)), root.asIssuer(), SubjectName.cn("One Level CA"));
        final GeneratedCertificate limited = issuer.createIntermediateCa(
                CaProfile.withPathLength(Algorithms.ED25519, 0, Duration.ofDays(365)), oneLevel.asIssuer(), SubjectName.cn("Limited CA"));
        final GeneratedCertificate unlimitedBelowOneLevel = issuer.createIntermediateCa(
                CaProfile.unlimited(Algorithms.ED25519, Duration.ofDays(365)), oneLevel.asIssuer(), SubjectName.cn("Unlimited CA"));

        assertThatThrownBy(() -> issuer.createIntermediateCa(
                CaProfile.unlimited(Algorithms.ED25519, Duration.ofDays(365)), limited.asIssuer(), SubjectName.cn("One Level Too Deep")))
                .isInstanceOf(IssuanceRejectedException.class)
                .hasMessageContaining("path length")
                .hasMessageContaining("Limited CA");
        assertThatThrownBy(() -> issuer.createIntermediateCa(
                CaProfile.unlimited(Algorithms.ED25519, Duration.ofDays(365)), unlimitedBelowOneLevel.asIssuer(), SubjectName.cn("Too Deep For Its Grandparent")))
                .as("the limit of a CA further up the chain counts too")
                .isInstanceOf(IssuanceRejectedException.class)
                .hasMessageContaining("path length")
                .hasMessageContaining("One Level CA");
    }

    @Test
    void pathValidationRejectsACaBelowAUsedUpPathLength() {
        final GeneratedCertificate root = PkiTestSupport.root(Algorithms.ED25519);
        final GeneratedCertificate limited = issuer.createIntermediateCa(
                CaProfile.withPathLength(Algorithms.ED25519, 0, Duration.ofDays(365)), root.asIssuer(), SubjectName.cn("Limited CA"));
        final GeneratedCertificate below = PkiTestSupport.caSignedWithoutChecks(limited, "One Level Too Deep");
        final GeneratedCertificate leaf = issuer.issue(SERVER, below.asIssuer(),
                IssuanceRequest.of(SubjectName.cn("node-1"), NODE_SANS, LIFETIME));

        assertThatThrownBy(() -> ChainValidator.validatePath(leaf.certificate(),
                List.of(below.certificate(), limited.certificate()), Set.of(root.certificate()), NOW))
                .isInstanceOf(ChainValidationException.class);
    }

    // --- Issuer ---

    @Test
    void anIssuerMustBeACaAndHoldTheMatchingKey() throws Exception {
        final GeneratedCertificate root = PkiTestSupport.root(Algorithms.ED25519);
        final GeneratedCertificate leaf = issuer.issue(CLIENT, root.asIssuer(), IssuanceRequest.of(SubjectName.cn("client-1"), LIFETIME));
        final KeyPair otherKey = KeyUtils.generateKeyPair(Algorithms.ED25519);

        assertThatThrownBy(() -> new Issuer(leaf.certificate(), leaf.privateKey(), leaf.chain()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("is not a CA");
        assertThatThrownBy(() -> new Issuer(root.certificate(), otherKey.getPrivate(), List.of()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("does not belong");
    }

    @Test
    void keyMaterialDoesNotLeakThroughToString() {
        final GeneratedCertificate root = PkiTestSupport.root(Algorithms.ED25519);

        assertThat(root.toString()).contains("<hidden>").doesNotContain(root.privateKey().toString());
        assertThat(root.asIssuer().toString()).contains("<hidden>").doesNotContain(root.privateKey().toString());
    }
}
