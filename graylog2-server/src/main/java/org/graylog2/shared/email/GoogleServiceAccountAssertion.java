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
package org.graylog2.shared.email;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.core.JsonLocation;
import com.fasterxml.jackson.core.JsonParseException;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.common.base.Strings;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.SecurityException;
import jakarta.annotation.Nullable;
import org.bouncycastle.asn1.pkcs.PrivateKeyInfo;
import org.bouncycastle.openssl.PEMParser;
import org.bouncycastle.openssl.jcajce.JcaPEMKeyConverter;

import javax.mail.MessagingException;

import java.io.IOException;
import java.io.StringReader;
import java.nio.charset.CharacterCodingException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.PrivateKey;
import java.security.interfaces.RSAPrivateKey;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

import static java.util.Objects.requireNonNull;
import static org.graylog2.shared.utilities.StringUtils.f;

/**
 * Creates the signed JWT that a Google service account exchanges for an access token (JWT bearer grant, RFC 7523
 * section 2.1). With domain-wide delegation, the service account acts on behalf of the mailbox given as subject:
 * <a href="https://developers.google.com/identity/protocols/oauth2/service-account#authorizingrequests">Google
 * service accounts</a>.
 * <p>
 * The key file is read for every assertion. Assertions are only needed when a new access token is requested (about
 * once an hour), and this way a new key is picked up without a restart.
 */
class GoogleServiceAccountAssertion {
    static final String GRANT_TYPE = "urn:ietf:params:oauth:grant-type:jwt-bearer";

    /**
     * The assertion is sent right away, so it doesn't have to be valid for long. Google accepts at most one hour.
     */
    static final Duration LIFETIME = Duration.ofMinutes(5);

    private static final String BYTE_ORDER_MARK = "﻿";

    private final ObjectMapper objectMapper;
    private final Clock clock;

    GoogleServiceAccountAssertion(ObjectMapper objectMapper, Clock clock) {
        this.objectMapper = requireNonNull(objectMapper, "objectMapper");
        this.clock = requireNonNull(clock, "clock");
    }

    /**
     * @param keyFile  the service account key file (JSON)
     * @param subject  the mailbox the service account acts on behalf of
     * @param scope    the requested scopes, separated by spaces
     * @param audience the token endpoint the assertion is sent to
     * @throws MessagingException if the key file can't be used
     */
    String create(Path keyFile, String subject, String scope, String audience) throws MessagingException {
        final ServiceAccountKey serviceAccount = readKeyFile(keyFile);
        final PrivateKey privateKey = parsePrivateKey(keyFile, serviceAccount.privateKey());
        final Instant now = clock.instant();

        try {
            return Jwts.builder()
                    .header()
                    .type("JWT")
                    .keyId(Strings.emptyToNull(serviceAccount.privateKeyId()))
                    .and()
                    .issuer(serviceAccount.clientEmail())
                    .subject(subject)
                    .audience().single(audience)
                    .claim("scope", scope)
                    .issuedAt(Date.from(now))
                    .expiration(Date.from(now.plus(LIFETIME)))
                    .signWith(privateKey, Jwts.SIG.RS256)
                    .compact();
        } catch (SecurityException e) {
            throw new MessagingException(f("Failed to sign Google service account assertion with the key in <%s>: %s",
                    keyFile, e.getMessage()), e);
        }
    }

    private ServiceAccountKey readKeyFile(Path keyFile) throws MessagingException {
        final String content;
        try {
            content = Files.readString(keyFile);
        } catch (CharacterCodingException e) {
            throw new MessagingException(f("Google service account key file <%s> is not a UTF-8 encoded JSON key file. "
                    + "Save it as UTF-8, or create a JSON key if it is a P12 key (P12 keys are not supported)", keyFile));
        } catch (IOException e) {
            throw new MessagingException(f("Failed to read Google service account key file <%s>: %s", keyFile, e.getMessage()), e);
        }
        // Some editors save files with a byte order mark, which the JSON parser rejects when reading from a string.
        final String json = content.startsWith(BYTE_ORDER_MARK) ? content.substring(BYTE_ORDER_MARK.length()) : content;
        if (json.isBlank()) {
            throw new MessagingException(f("Google service account key file <%s> is empty", keyFile));
        }

        final ServiceAccountKey serviceAccount;
        try {
            serviceAccount = objectMapper.readValue(json, ServiceAccountKey.class);
        } catch (JsonProcessingException e) {
            // Don't include the parser's message, it can quote parts of the file, which contains the private key.
            final JsonLocation location = e.getLocation();
            final String position = location == null ? "" : f(" (line %d, column %d)", location.getLineNr(), location.getColumnNr());
            // Parse errors mean broken JSON, anything else valid JSON in an unexpected shape (e.g. a field of the wrong type).
            throw new MessagingException(e instanceof JsonParseException
                    ? f("Google service account key file <%s> is not valid JSON%s", keyFile, position)
                    : f("Google service account key file <%s> is not a valid service account key%s", keyFile, position));
        }
        if (serviceAccount == null) {
            // The file contains only the JSON literal null.
            throw new MessagingException(f("Google service account key file <%s> is not a valid service account key", keyFile));
        }
        if (!"service_account".equals(serviceAccount.type())) {
            throw new MessagingException(f("Google service account key file <%s> has type <%s> instead of <service_account>",
                    keyFile, serviceAccount.type()));
        }
        final List<String> missing = new ArrayList<>();
        if (Strings.isNullOrEmpty(serviceAccount.clientEmail())) {
            missing.add("client_email");
        }
        if (Strings.isNullOrEmpty(serviceAccount.privateKey())) {
            missing.add("private_key");
        }
        if (!missing.isEmpty()) {
            throw new MessagingException(f("Google service account key file <%s> does not contain: %s", keyFile,
                    String.join(", ", missing)));
        }
        return serviceAccount;
    }

    private static PrivateKey parsePrivateKey(Path keyFile, String pem) throws MessagingException {
        final Object object;
        try (PEMParser parser = new PEMParser(new StringReader(pem))) {
            object = parser.readObject();
        } catch (IOException | RuntimeException e) {
            // Invalid base64 makes the parser throw a runtime exception.
            // Don't include the message, it could contain parts of the key.
            throw new MessagingException(f("Failed to parse the private key in Google service account key file <%s>", keyFile));
        }
        if (!(object instanceof PrivateKeyInfo keyInfo)) {
            throw new MessagingException(f("Google service account key file <%s> does not contain a PKCS#8 private key", keyFile));
        }
        final PrivateKey privateKey;
        try {
            privateKey = new JcaPEMKeyConverter().getPrivateKey(keyInfo);
        } catch (IOException e) {
            throw new MessagingException(f("Failed to parse the private key in Google service account key file <%s>", keyFile));
        }
        if (!(privateKey instanceof RSAPrivateKey)) {
            throw new MessagingException(f("The private key in Google service account key file <%s> must be an RSA key", keyFile));
        }
        return privateKey;
    }

    /**
     * The relevant fields of a service account key file. Other fields (e.g. {@code token_uri}) are ignored, the
     * token endpoint is configured with {@code transport_email_auth_oauth2_token_url}.
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    record ServiceAccountKey(@JsonProperty("type") @Nullable String type,
                             @JsonProperty("client_email") @Nullable String clientEmail,
                             @JsonProperty("private_key_id") @Nullable String privateKeyId,
                             @JsonProperty("private_key") @Nullable String privateKey) {
        @Override
        public String toString() {
            return f("ServiceAccountKey{type=%s, clientEmail=%s, privateKeyId=%s}", type, clientEmail, privateKeyId);
        }
    }
}
