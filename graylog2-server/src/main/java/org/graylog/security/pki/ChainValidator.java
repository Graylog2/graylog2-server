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

import java.io.ByteArrayInputStream;
import java.security.GeneralSecurityException;
import java.security.cert.CertPathBuilder;
import java.security.cert.CertStore;
import java.security.cert.CertificateFactory;
import java.security.cert.CollectionCertStoreParameters;
import java.security.cert.PKIXBuilderParameters;
import java.security.cert.TrustAnchor;
import java.security.cert.X509CertSelector;
import java.security.cert.X509Certificate;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.graylog2.shared.utilities.StringUtils.f;

/**
 * Checks certificate chains.
 */
public final class ChainValidator {
    private static final int KEY_CERT_SIGN = 5;

    private ChainValidator() {
    }

    /**
     * Checks a parsed bundle. Always verified: every certificate is valid at the given time, every certificate is
     * signed by the next one, every issuing certificate is a CA that may sign certificates, no CA has more CA
     * certificates below it than its path length allows, and the private key, if present, belongs to the first
     * certificate. The requirements add what the consumer needs on top.
     *
     * @throws ChainValidationException naming the failed rule and the certificate it failed on
     */
    public static void validate(CertificateBundle bundle, ChainRequirements requirements, Instant at) {
        final List<X509Certificate> chain = bundle.chain();
        final X509Certificate first = bundle.first();

        for (final X509Certificate certificate : chain) {
            if (at.isBefore(certificate.getNotBefore().toInstant())) {
                throw new ChainValidationException(f("Certificate <%s> is not valid yet", name(certificate)));
            }
            if (!at.isBefore(certificate.getNotAfter().toInstant())) {
                throw new ChainValidationException(f("Certificate <%s> has expired", name(certificate)));
            }
        }

        for (int i = 0; i < chain.size() - 1; i++) {
            final X509Certificate certificate = chain.get(i);
            final X509Certificate issuer = chain.get(i + 1);
            requireCa(issuer);
            requireSignedBy(certificate, issuer);
            requirePathLength(issuer, chain.subList(0, i + 1));
        }

        if (bundle.privateKey().isPresent() && !KeyUtils.matches(bundle.privateKey().get(), first.getPublicKey())) {
            throw new ChainValidationException(f("The private key does not belong to certificate <%s>", name(first)));
        }

        if (requirements.firstMustBeCa()) {
            requireCa(first);
        }
        if (requirements.mustReachSelfSignedRoot()) {
            final X509Certificate last = chain.getLast();
            if (!last.getSubjectX500Principal().equals(last.getIssuerX500Principal())) {
                throw new ChainValidationException(f("The chain does not reach a self-signed root, it ends at <%s>", name(last)));
            }
            requireSignedBy(last, last);
        }

        final Algorithm firstAlgorithm;
        try {
            firstAlgorithm = Algorithm.of(first.getPublicKey());
        } catch (IllegalArgumentException e) {
            throw new ChainValidationException(f("Certificate <%s> has an unsupported key (allowed: %s)",
                    name(first), requirements.firstKey()), e);
        }
        if (!requirements.firstKey().allows(firstAlgorithm)) {
            throw new ChainValidationException(f("Certificate <%s> has a %s key (allowed: %s)",
                    name(first), firstAlgorithm.id(), requirements.firstKey()));
        }

        final Duration remaining = Duration.between(at, first.getNotAfter().toInstant());
        if (remaining.compareTo(requirements.minRemainingValidity()) < 0) {
            throw new ChainValidationException(f("Certificate <%s> expires in %s, but must stay valid for at least %s",
                    name(first), remaining, requirements.minRemainingValidity()));
        }
    }

    /**
     * Checks that a certificate leads to one of the trust anchors, through any number of the given intermediates,
     * at the given time. Uses the JDK's PKIX implementation, so basic constraints, path length limits, key usage
     * and name constraints in the chain are honoured. Revocation is not checked.
     *
     * @param intermediates certificates that may lie between the certificate and an anchor, in any order
     * @throws ChainValidationException if no valid path exists
     */
    public static void validatePath(X509Certificate certificate, Collection<X509Certificate> intermediates,
                                    Set<X509Certificate> anchors, Instant at) {
        if (anchors.isEmpty()) {
            throw new ChainValidationException("No trust anchor given");
        }
        try {
            // Re-read everything through the JDK's certificate factory, so the JDK's path builder works on its
            // own certificate type regardless of which provider produced the objects.
            final CertificateFactory factory = CertificateFactory.getInstance("X.509");
            final X509Certificate target = normalize(factory, certificate);

            final Set<TrustAnchor> trustAnchors = new HashSet<>();
            for (final X509Certificate anchor : anchors) {
                trustAnchors.add(new TrustAnchor(normalize(factory, anchor), null));
            }
            final List<X509Certificate> candidates = new ArrayList<>();
            candidates.add(target);
            for (final X509Certificate intermediate : intermediates) {
                candidates.add(normalize(factory, intermediate));
            }

            final X509CertSelector selector = new X509CertSelector();
            selector.setCertificate(target);
            final PKIXBuilderParameters parameters = new PKIXBuilderParameters(trustAnchors, selector);
            parameters.addCertStore(CertStore.getInstance("Collection", new CollectionCertStoreParameters(candidates)));
            parameters.setRevocationEnabled(false);
            parameters.setDate(Date.from(at));

            CertPathBuilder.getInstance("PKIX").build(parameters);
        } catch (GeneralSecurityException e) {
            throw new ChainValidationException(f("Certificate <%s> does not lead to a trusted CA: %s",
                    name(certificate), e.getMessage()), e);
        }
    }

    private static X509Certificate normalize(CertificateFactory factory, X509Certificate certificate) throws GeneralSecurityException {
        return (X509Certificate) factory.generateCertificate(new ByteArrayInputStream(certificate.getEncoded()));
    }

    private static void requireCa(X509Certificate certificate) {
        if (certificate.getBasicConstraints() < 0) {
            throw new ChainValidationException(f("Certificate <%s> is not a CA", name(certificate)));
        }
        final boolean[] keyUsage = certificate.getKeyUsage();
        if (keyUsage != null && !keyUsage[KEY_CERT_SIGN]) {
            throw new ChainValidationException(f("Certificate <%s> is not allowed to sign certificates", name(certificate)));
        }
    }

    private static void requirePathLength(X509Certificate ca, List<X509Certificate> below) {
        final long casBelow = below.stream().filter(certificate -> certificate.getBasicConstraints() >= 0).count();
        final int pathLength = ca.getBasicConstraints();
        if (pathLength < casBelow) {
            throw new ChainValidationException(f("Certificate <%s> has path length %d, but the chain has %d CA certificate(s) below it",
                    name(ca), pathLength, casBelow));
        }
    }

    private static void requireSignedBy(X509Certificate certificate, X509Certificate issuer) {
        try {
            certificate.verify(issuer.getPublicKey());
        } catch (GeneralSecurityException e) {
            throw new ChainValidationException(f("Certificate <%s> is not signed by <%s>", name(certificate), name(issuer)), e);
        }
    }

    private static String name(X509Certificate certificate) {
        return certificate.getSubjectX500Principal().getName();
    }
}
