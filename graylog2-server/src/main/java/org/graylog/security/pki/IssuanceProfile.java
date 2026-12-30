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

import javax.naming.NamingException;
import javax.naming.directory.Attribute;
import javax.naming.ldap.LdapName;
import javax.naming.ldap.Rdn;
import javax.security.auth.x500.X500Principal;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import static org.graylog2.shared.utilities.StringUtils.f;

/**
 * The complete policy for one kind of end-entity certificate. {@link CertificateIssuer} enforces it.
 *
 * @param name                for errors, logs and audit
 * @param subjectKeys         the subject key algorithms accepted from a CSR
 * @param generatedKey        the algorithm of keys the core generates for this profile, or null if the profile only
 *                            issues from CSRs
 * @param usage               what the certificate is for
 * @param subject             where the subject comes from
 * @param sans                where the subject alternative names come from
 * @param minLifetime         the shortest lifetime a request may ask for
 * @param maxLifetime         the longest lifetime a request may ask for
 * @param reservedCommonNames common names a request must not use, compared without regard to case
 */
public record IssuanceProfile(String name,
                              AllowedKeys subjectKeys,
                              @Nullable Algorithm generatedKey,
                              Usage usage,
                              SubjectPolicy subject,
                              SanPolicy sans,
                              Duration minLifetime,
                              Duration maxLifetime,
                              Set<String> reservedCommonNames) {
    private static final Duration DEFAULT_MIN_LIFETIME = Duration.ofSeconds(1);
    private static final Duration DEFAULT_MAX_LIFETIME = Duration.ofDays(100 * 365);

    public IssuanceProfile {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(subjectKeys, "subjectKeys");
        Objects.requireNonNull(usage, "usage");
        Objects.requireNonNull(subject, "subject");
        Objects.requireNonNull(sans, "sans");
        Objects.requireNonNull(minLifetime, "minLifetime");
        Objects.requireNonNull(maxLifetime, "maxLifetime");
        if (minLifetime.isNegative() || minLifetime.isZero() || maxLifetime.compareTo(minLifetime) < 0) {
            throw new IllegalArgumentException(f("Profile '%s' has an invalid lifetime range: %s to %s", name, minLifetime, maxLifetime));
        }
        reservedCommonNames = reservedCommonNames.stream()
                .map(IssuanceProfile::fold)
                .collect(Collectors.toUnmodifiableSet());
    }

    /**
     * Looks for a reserved common name in a subject, reading the subject the way the programs that later check the
     * certificate do. OpenSearch, for one, renders the subject as text, parses that as an LDAP name and compares
     * upper-cased values, so {@code "graylog-admin"} in quotes or with a dotless i is the reserved name to it.
     *
     * @return the reserved name the subject carries, if any
     */
    Optional<String> findReservedName(SubjectName subject) {
        if (reservedCommonNames.isEmpty()) {
            return Optional.empty();
        }
        final List<String> candidates = new ArrayList<>(subject.commonNames());
        final X500Principal principal = subject.toPrincipal();
        for (final String rendered : List.of(principal.toString(), principal.getName(X500Principal.RFC2253),
                principal.getName(X500Principal.RFC1779))) {
            try {
                for (final Rdn rdn : new LdapName(rendered).getRdns()) {
                    final Attribute commonNames = rdn.toAttributes().get("CN");
                    if (commonNames != null) {
                        for (final Object value : Collections.list(commonNames.getAll())) {
                            if (value instanceof String string) {
                                candidates.add(string);
                            }
                        }
                    }
                }
            } catch (NamingException e) {
                throw new IssuanceRejectedException(f("Profile '%s' cannot check the subject for reserved names: %s",
                        name, e.getMessage()));
            }
        }
        return candidates.stream().map(IssuanceProfile::fold).filter(reservedCommonNames::contains).findFirst();
    }

    private static String fold(String commonName) {
        // Upper-casing first is what maps look-alikes such as the dotless i onto their ASCII letter.
        return commonName.strip().toUpperCase(Locale.ENGLISH).toLowerCase(Locale.ENGLISH);
    }

    public static Builder builder(String name) {
        return new Builder(name);
    }

    public static final class Builder {
        private final String name;
        private AllowedKeys subjectKeys = AllowedKeys.none();
        private Algorithm generatedKey;
        private Usage usage;
        private SubjectPolicy subject;
        private SanPolicy sans = SanPolicy.NONE;
        private Duration minLifetime = DEFAULT_MIN_LIFETIME;
        private Duration maxLifetime = DEFAULT_MAX_LIFETIME;
        private Set<String> reservedCommonNames = Set.of();

        private Builder(String name) {
            this.name = name;
        }

        public Builder subjectKeys(AllowedKeys subjectKeys) {
            this.subjectKeys = subjectKeys;
            return this;
        }

        public Builder generatedKey(Algorithm generatedKey) {
            this.generatedKey = generatedKey;
            return this;
        }

        public Builder usage(Usage usage) {
            this.usage = usage;
            return this;
        }

        public Builder subject(SubjectPolicy subject) {
            this.subject = subject;
            return this;
        }

        public Builder sans(SanPolicy sans) {
            this.sans = sans;
            return this;
        }

        public Builder lifetime(Duration min, Duration max) {
            this.minLifetime = min;
            this.maxLifetime = max;
            return this;
        }

        public Builder reservedCommonNames(String... commonNames) {
            this.reservedCommonNames = Set.of(commonNames);
            return this;
        }

        public IssuanceProfile build() {
            return new IssuanceProfile(name, subjectKeys, generatedKey, usage, subject, sans, minLifetime,
                    maxLifetime, reservedCommonNames);
        }
    }
}
