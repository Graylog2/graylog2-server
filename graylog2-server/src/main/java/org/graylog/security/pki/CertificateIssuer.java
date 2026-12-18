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

import jakarta.annotation.Nullable;
import org.bouncycastle.asn1.x500.X500Name;
import org.bouncycastle.asn1.x509.BasicConstraints;
import org.bouncycastle.asn1.x509.ExtendedKeyUsage;
import org.bouncycastle.asn1.x509.Extension;
import org.bouncycastle.asn1.x509.KeyPurposeId;
import org.bouncycastle.asn1.x509.KeyUsage;
import org.bouncycastle.asn1.x509.SubjectPublicKeyInfo;
import org.bouncycastle.cert.X509CertificateHolder;
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter;
import org.bouncycastle.cert.jcajce.JcaX509ExtensionUtils;
import org.bouncycastle.cert.jcajce.JcaX509v3CertificateBuilder;
import org.bouncycastle.operator.ContentSigner;
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder;
import org.graylog2.shared.SuppressForbidden;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.math.BigInteger;
import java.security.GeneralSecurityException;
import java.security.KeyPair;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.SecureRandom;
import java.security.cert.X509Certificate;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Objects;

import static org.graylog2.shared.utilities.StringUtils.f;

/**
 * Builds certificates. This is the only class that does.
 * <p>
 * Every end-entity certificate is issued under an {@link IssuanceProfile}, every CA certificate under a
 * {@link CaProfile}. Whatever the profile says, each certificate gets:
 * <ul>
 *   <li>a random 128-bit serial number</li>
 *   <li>critical basic constraints, a subject key identifier, and an authority key identifier unless self-signed</li>
 *   <li>{@code notBefore} backdated by {@link #BACKDATE}, but never earlier than the issuer's {@code notBefore}</li>
 *   <li>{@code notAfter} capped at the issuer's expiry</li>
 *   <li>the issuer name copied from the issuer certificate's encoded subject</li>
 *   <li>a signature scheme that follows from the issuer's key alone</li>
 * </ul>
 * Nothing here knows how keys and certificates are stored.
 */
public final class CertificateIssuer {
    private static final Logger LOG = LoggerFactory.getLogger(CertificateIssuer.class);

    /**
     * How far {@code notBefore} lies in the past, so a peer whose clock runs behind accepts a fresh certificate.
     */
    public static final Duration BACKDATE = Duration.ofMinutes(5);

    private static final SecureRandom SERIAL_RNG = new SecureRandom();

    private final Clock clock;

    public CertificateIssuer(Clock clock) {
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    /**
     * Issues a certificate for a key the requester holds. The {@link VerifiedCsr} type guarantees that the
     * requester has proven possession of that key.
     *
     * @throws IssuanceRejectedException if the request does not satisfy the profile
     * @throws IllegalStateException     if the issuer has expired
     */
    public X509Certificate issue(IssuanceProfile profile, Issuer issuer, VerifiedCsr csr, IssuanceRequest request) {
        final PublicKey subjectKey;
        final Algorithm subjectAlgorithm;
        try {
            subjectKey = csr.publicKey();
            subjectAlgorithm = Algorithm.of(subjectKey);
        } catch (IllegalArgumentException e) {
            throw new IssuanceRejectedException(f("Profile '%s' does not accept the key in this CSR (allowed: %s): %s",
                    profile.name(), profile.subjectKeys(), e.getMessage()));
        }
        if (!profile.subjectKeys().allows(subjectAlgorithm)) {
            throw new IssuanceRejectedException(f("Profile '%s' does not accept %s keys (allowed: %s)",
                    profile.name(), subjectAlgorithm.id(), profile.subjectKeys()));
        }

        final SubjectName subject = resolveSubject(profile, request, csr);
        final List<San> sans = resolveSans(profile, request);
        checkLifetime(profile, request);

        return build(new Spec(subject.toX500Name(), subjectKey, issuer.certificate(), issuer.privateKey(),
                new BasicConstraints(false), keyUsageBits(profile.usage(), subjectAlgorithm),
                extendedKeyUsages(profile.usage()), sans, request.lifetime()));
    }

    /**
     * Generates a key and issues a certificate for it.
     *
     * @throws IssuanceRejectedException if the request does not satisfy the profile
     * @throws IllegalStateException     if the issuer has expired
     */
    public GeneratedCertificate issue(IssuanceProfile profile, Issuer issuer, IssuanceRequest request) {
        final Algorithm keyAlgorithm = generatedKeyOf(profile);
        final SubjectName subject = resolveSubject(profile, request, null);
        final List<San> sans = resolveSans(profile, request);
        checkLifetime(profile, request);

        final KeyPair keyPair = generateKeyPair(keyAlgorithm);
        final X509Certificate certificate = build(new Spec(subject.toX500Name(), keyPair.getPublic(),
                issuer.certificate(), issuer.privateKey(), new BasicConstraints(false),
                keyUsageBits(profile.usage(), keyAlgorithm), extendedKeyUsages(profile.usage()), sans,
                request.lifetime()));
        return new GeneratedCertificate(certificate, keyPair.getPrivate(), issuer.chainIncludingSelf());
    }

    /**
     * Generates a key and a self-signed end-entity certificate for it. The result is never a CA.
     *
     * @throws IssuanceRejectedException if the request does not satisfy the profile
     */
    public GeneratedCertificate selfSigned(IssuanceProfile profile, IssuanceRequest request) {
        final Algorithm keyAlgorithm = generatedKeyOf(profile);
        final SubjectName subject = resolveSubject(profile, request, null);
        final List<San> sans = resolveSans(profile, request);
        checkLifetime(profile, request);

        final KeyPair keyPair = generateKeyPair(keyAlgorithm);
        final X509Certificate certificate = build(new Spec(subject.toX500Name(), keyPair.getPublic(), null,
                keyPair.getPrivate(), new BasicConstraints(false), keyUsageBits(profile.usage(), keyAlgorithm),
                extendedKeyUsages(profile.usage()), sans, request.lifetime()));
        return new GeneratedCertificate(certificate, keyPair.getPrivate(), List.of());
    }

    /**
     * Generates a key and a self-signed root CA certificate for it.
     */
    public GeneratedCertificate createRootCa(CaProfile profile, SubjectName subject) {
        final KeyPair keyPair = generateKeyPair(profile.key());
        final X509Certificate certificate = build(new Spec(subject.toX500Name(), keyPair.getPublic(), null,
                keyPair.getPrivate(), caConstraints(profile), KeyUsage.keyCertSign | KeyUsage.cRLSign, List.of(),
                List.of(), profile.validity()));
        return new GeneratedCertificate(certificate, keyPair.getPrivate(), List.of());
    }

    /**
     * Generates a key and a CA certificate for it, signed by the given issuer. The new CA's key algorithm comes
     * from the profile, not from the issuer.
     *
     * @throws IllegalStateException     if the issuer has expired
     * @throws IssuanceRejectedException if a path length limit in the issuer's chain leaves no room for another CA
     */
    public GeneratedCertificate createIntermediateCa(CaProfile profile, Issuer issuer, SubjectName subject) {
        requireRoomForAnotherCa(issuer);
        final KeyPair keyPair = generateKeyPair(profile.key());
        final X509Certificate certificate = build(new Spec(subject.toX500Name(), keyPair.getPublic(),
                issuer.certificate(), issuer.privateKey(), caConstraints(profile),
                KeyUsage.keyCertSign | KeyUsage.cRLSign, List.of(), List.of(), profile.validity()));
        return new GeneratedCertificate(certificate, keyPair.getPrivate(), issuer.chainIncludingSelf());
    }

    /**
     * Issues an end-entity certificate from explicit extension values instead of a profile.
     * <p>
     * Exists only for {@link CertificateBuilder}, which still exposes raw key usage bits to its callers. It goes
     * away together with that class.
     */
    GeneratedCertificate issueWithoutProfile(Issuer issuer, Algorithm keyAlgorithm, SubjectName subject,
                                             int keyUsageBits, List<KeyPurposeId> extendedKeyUsages,
                                             List<San> sans, Duration lifetime) {
        final KeyPair keyPair = generateKeyPair(keyAlgorithm);
        final X509Certificate certificate = build(new Spec(subject.toX500Name(), keyPair.getPublic(),
                issuer.certificate(), issuer.privateKey(), new BasicConstraints(false), keyUsageBits,
                extendedKeyUsages, sans, lifetime));
        return new GeneratedCertificate(certificate, keyPair.getPrivate(), issuer.chainIncludingSelf());
    }

    /**
     * A CA's path length limits how many CA certificates may follow it in a chain. Peers reject every certificate
     * the new CA would issue if the issuer, or a CA above it, does not allow that many.
     */
    private static void requireRoomForAnotherCa(Issuer issuer) {
        final List<X509Certificate> chain = issuer.chainIncludingSelf();
        for (int i = 0; i < chain.size(); i++) {
            final X509Certificate ca = chain.get(i);
            // The new CA plus the CAs between it and this one.
            final int casBelow = i + 1;
            final int pathLength = ca.getBasicConstraints();
            if (pathLength >= 0 && pathLength < casBelow) {
                throw new IssuanceRejectedException(f("CA <%s> has path length %d and cannot have %d CA level(s) below it",
                        ca.getSubjectX500Principal().getName(), pathLength, casBelow));
            }
        }
    }

    private static Algorithm generatedKeyOf(IssuanceProfile profile) {
        if (profile.generatedKey() == null) {
            throw new IssuanceRejectedException(f("Profile '%s' only issues certificates from a CSR", profile.name()));
        }
        return profile.generatedKey();
    }

    private static SubjectName resolveSubject(IssuanceProfile profile, IssuanceRequest request, @Nullable VerifiedCsr csr) {
        final SubjectName subject = switch (profile.subject()) {
            case SubjectPolicy.FromRequest ignored -> {
                if (request.subject() == null) {
                    throw new IssuanceRejectedException(f("Profile '%s' needs a subject in the request", profile.name()));
                }
                yield request.subject();
            }
            case SubjectPolicy.FromCsr ignored -> {
                if (csr == null) {
                    throw new IssuanceRejectedException(f("Profile '%s' takes the subject from a CSR, but none was given", profile.name()));
                }
                if (request.subject() != null) {
                    throw new IssuanceRejectedException(f("Profile '%s' takes the subject from the CSR, the request must not supply one", profile.name()));
                }
                // The subject is copied as encoded, so it must leave no doubt about the name it carries: programs
                // that read a certificate's common name disagree on subjects with several or with combined ones.
                final SubjectName csrSubject = csr.subject();
                if (csrSubject.commonNames().size() != 1 || csrSubject.hasMultiValuedRdn()) {
                    throw new IssuanceRejectedException(f("Profile '%s' needs a CSR subject with exactly one common name and no multi-valued attributes", profile.name()));
                }
                if (!csrSubject.hasOnlyPlainCommonNames()) {
                    throw new IssuanceRejectedException(f("Profile '%s' needs a CSR whose common name is encoded as UTF8String or PrintableString", profile.name()));
                }
                yield csrSubject;
            }
            case SubjectPolicy.Fixed fixed -> {
                if (request.subject() != null) {
                    throw new IssuanceRejectedException(f("Profile '%s' fixes the subject, the request must not supply one", profile.name()));
                }
                yield fixed.name();
            }
        };

        // A fixed subject is the profile's own choice, so the reserved names do not apply to it.
        if (!(profile.subject() instanceof SubjectPolicy.Fixed)) {
            profile.findReservedName(subject).ifPresent(reserved -> {
                throw new IssuanceRejectedException(f("Profile '%s' does not issue certificates for the reserved name '%s'", profile.name(), reserved));
            });
        }
        return subject;
    }

    private static List<San> resolveSans(IssuanceProfile profile, IssuanceRequest request) {
        return switch (profile.sans()) {
            case NONE -> {
                if (!request.sans().isEmpty()) {
                    throw new IssuanceRejectedException(f("Profile '%s' does not allow subject alternative names", profile.name()));
                }
                yield List.of();
            }
            case FROM_REQUEST -> {
                if (request.sans().isEmpty()) {
                    throw new IssuanceRejectedException(f("Profile '%s' needs subject alternative names in the request", profile.name()));
                }
                yield request.sans();
            }
        };
    }

    private static void checkLifetime(IssuanceProfile profile, IssuanceRequest request) {
        final Duration lifetime = request.lifetime();
        if (lifetime.compareTo(profile.minLifetime()) < 0 || lifetime.compareTo(profile.maxLifetime()) > 0) {
            throw new IssuanceRejectedException(f("Profile '%s' issues certificates valid for %s to %s, but %s was requested",
                    profile.name(), profile.minLifetime(), profile.maxLifetime(), lifetime));
        }
    }

    /**
     * Key encipherment only has a meaning for RSA, where a TLS server may use it for key exchange.
     */
    static int keyUsageBits(Usage usage, Algorithm subjectAlgorithm) {
        final boolean server = usage == Usage.TLS_SERVER || usage == Usage.TLS_SERVER_AND_CLIENT;
        if (server && subjectAlgorithm instanceof Rsa) {
            return KeyUsage.digitalSignature | KeyUsage.keyEncipherment;
        }
        return KeyUsage.digitalSignature;
    }

    private static List<KeyPurposeId> extendedKeyUsages(Usage usage) {
        return switch (usage) {
            case TLS_SERVER -> List.of(KeyPurposeId.id_kp_serverAuth);
            case TLS_CLIENT -> List.of(KeyPurposeId.id_kp_clientAuth);
            case TLS_SERVER_AND_CLIENT -> List.of(KeyPurposeId.id_kp_serverAuth, KeyPurposeId.id_kp_clientAuth);
            case SIGNATURE -> List.of();
        };
    }

    private static BasicConstraints caConstraints(CaProfile profile) {
        return profile.pathLength().isPresent()
                ? new BasicConstraints(profile.pathLength().getAsInt())
                : new BasicConstraints(true);
    }

    private static KeyPair generateKeyPair(Algorithm algorithm) {
        try {
            return KeyUtils.generateKeyPair(algorithm);
        } catch (GeneralSecurityException e) {
            throw new PkiException(f("Cannot generate a key pair for %s", algorithm.id()), e);
        }
    }

    private static BigInteger generateSerialNumber() {
        final byte[] bytes = new byte[16];
        SERIAL_RNG.nextBytes(bytes);
        bytes[0] |= 0x01; // Guarantee non-zero for RFC 5280 compliance
        return new BigInteger(1, bytes);
    }

    /**
     * Everything that differs between certificates.
     *
     * @param issuerCertificate null for a self-signed certificate, which {@code signingKey} then belongs to
     */
    private record Spec(X500Name subject,
                        PublicKey subjectKey,
                        @Nullable X509Certificate issuerCertificate,
                        PrivateKey signingKey,
                        BasicConstraints basicConstraints,
                        int keyUsageBits,
                        List<KeyPurposeId> extendedKeyUsages,
                        List<San> sans,
                        Duration lifetime) {
    }

    @SuppressForbidden("The one place that builds certificates")
    private X509Certificate build(Spec spec) {
        final Instant now = Instant.now(clock);
        final X509Certificate issuerCertificate = spec.issuerCertificate();
        final boolean selfSigned = issuerCertificate == null;

        Instant notBefore = now.minus(BACKDATE);
        Instant notAfter = now.plus(spec.lifetime());
        if (!selfSigned) {
            final Instant issuerNotBefore = issuerCertificate.getNotBefore().toInstant();
            final Instant issuerNotAfter = issuerCertificate.getNotAfter().toInstant();
            if (!now.isBefore(issuerNotAfter)) {
                throw new IllegalStateException("Issuer certificate has expired");
            }
            // A signed certificate must never be valid outside its issuer's validity.
            if (notBefore.isBefore(issuerNotBefore)) {
                notBefore = issuerNotBefore;
            }
            if (notAfter.isAfter(issuerNotAfter)) {
                LOG.debug("Capping certificate lifetime from {} to {} days (issuer expires {})",
                        spec.lifetime().toDays(), Duration.between(now, issuerNotAfter).toDays(), issuerNotAfter);
                notAfter = issuerNotAfter;
            }
        }

        // The issuer name is the issuer certificate's subject exactly as encoded. Rebuilding it from a string
        // can change the RDN order or the string types, and path building compares the encoded bytes.
        final X500Name issuerName = selfSigned
                ? spec.subject()
                : X500Name.getInstance(issuerCertificate.getSubjectX500Principal().getEncoded());
        final Algorithm signingAlgorithm = Algorithm.of(selfSigned ? spec.subjectKey() : issuerCertificate.getPublicKey());

        try {
            final JcaX509v3CertificateBuilder builder = new JcaX509v3CertificateBuilder(
                    issuerName,
                    generateSerialNumber(),
                    Date.from(notBefore),
                    Date.from(notAfter),
                    spec.subject(),
                    spec.subjectKey()
            );

            builder.addExtension(Extension.basicConstraints, true, spec.basicConstraints());
            builder.addExtension(Extension.keyUsage, true, new KeyUsage(spec.keyUsageBits()));
            if (!spec.extendedKeyUsages().isEmpty()) {
                builder.addExtension(Extension.extendedKeyUsage, false,
                        new ExtendedKeyUsage(spec.extendedKeyUsages().toArray(KeyPurposeId[]::new)));
            }

            final JcaX509ExtensionUtils extensionUtils = new JcaX509ExtensionUtils();
            builder.addExtension(Extension.subjectKeyIdentifier, false,
                    extensionUtils.createSubjectKeyIdentifier(SubjectPublicKeyInfo.getInstance(spec.subjectKey().getEncoded())));
            if (!selfSigned) {
                builder.addExtension(Extension.authorityKeyIdentifier, false,
                        extensionUtils.createAuthorityKeyIdentifier(issuerCertificate));
            }
            if (!spec.sans().isEmpty()) {
                builder.addExtension(Extension.subjectAlternativeName, false, Sans.toGeneralNames(spec.sans()));
            }

            final ContentSigner signer = new JcaContentSignerBuilder(signingAlgorithm.signatureAlgorithm())
                    .setProvider(PkiProvider.name())
                    .build(spec.signingKey());
            final X509CertificateHolder holder = builder.build(signer);
            return new JcaX509CertificateConverter().setProvider(PkiProvider.name()).getCertificate(holder);
        } catch (Exception e) {
            throw new PkiException(f("Cannot build certificate for <%s>", spec.subject()), e);
        }
    }
}
