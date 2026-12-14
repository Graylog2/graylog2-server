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

import com.fasterxml.jackson.databind.ObjectMapper;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jws;
import io.jsonwebtoken.Jwts;
import org.graylog2.shared.bindings.providers.ObjectMapperProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.mail.MessagingException;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.NoSuchAlgorithmException;
import java.security.PrivateKey;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.graylog2.shared.utilities.StringUtils.f;

class GoogleServiceAccountAssertionTest {
    private static final Instant NOW = Instant.parse("2026-12-02T10:00:00Z");
    private static final String TOKEN_URL = "https://oauth2.googleapis.com/token";
    private static final String SCOPE = "https://mail.google.com/";
    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapperProvider().get();

    @TempDir
    private Path tempDir;

    private final GoogleServiceAccountAssertion assertion =
            new GoogleServiceAccountAssertion(OBJECT_MAPPER, Clock.fixed(NOW, ZoneOffset.UTC));

    @Test
    void createsAssertionInGoogleFormat() throws Exception {
        final ServiceAccount serviceAccount = ServiceAccount.write(tempDir);

        final Jws<Claims> jws = parse(assertion.create(serviceAccount.keyFile(), "graylog@example.com", SCOPE, TOKEN_URL),
                serviceAccount.keyPair());

        assertThat(jws.getHeader().getAlgorithm()).isEqualTo("RS256");
        assertThat(jws.getHeader().getType()).isEqualTo("JWT");
        assertThat(jws.getHeader().getKeyId()).isEqualTo(ServiceAccount.PRIVATE_KEY_ID);
        final Claims claims = jws.getPayload();
        assertThat(claims.getIssuer()).isEqualTo(ServiceAccount.CLIENT_EMAIL);
        assertThat(claims.getSubject()).isEqualTo("graylog@example.com");
        assertThat(claims.getAudience()).containsExactly(TOKEN_URL);
        assertThat(claims.get("scope", String.class)).isEqualTo(SCOPE);
        assertThat(claims.getIssuedAt()).isEqualTo(Date.from(NOW));
        assertThat(claims.getExpiration()).isEqualTo(Date.from(NOW.plus(GoogleServiceAccountAssertion.LIFETIME)));
    }

    @Test
    void omitsKeyIdIfKeyFileHasNone() throws Exception {
        final ServiceAccount serviceAccount = ServiceAccount.write(tempDir, fields -> fields.remove("private_key_id"));

        final Jws<Claims> jws = parse(assertion.create(serviceAccount.keyFile(), "graylog@example.com", SCOPE, TOKEN_URL),
                serviceAccount.keyPair());

        assertThat(jws.getHeader().getKeyId()).isNull();
    }

    @Test
    void failsForInvalidJsonWithoutQuotingTheFile() throws Exception {
        final Path keyFile = Files.writeString(tempDir.resolve("key.json"), "{\"private_key\": secret-key-material}");

        assertThatThrownBy(() -> assertion.create(keyFile, "graylog@example.com", SCOPE, TOKEN_URL))
                .isInstanceOf(MessagingException.class)
                .hasMessageStartingWith(f("Google service account key file <%s> is not valid JSON (line 1, column", keyFile))
                .hasMessageNotContaining("secret-key-material")
                .hasNoCause();
    }

    @Test
    void failsForEmptyFile() throws Exception {
        final Path keyFile = Files.writeString(tempDir.resolve("key.json"), " \n");

        assertThatThrownBy(() -> assertion.create(keyFile, "graylog@example.com", SCOPE, TOKEN_URL))
                .isInstanceOf(MessagingException.class)
                .hasMessage(f("Google service account key file <%s> is empty", keyFile));
    }

    @Test
    void failsForNullJson() throws Exception {
        final Path keyFile = Files.writeString(tempDir.resolve("key.json"), "null");

        assertThatThrownBy(() -> assertion.create(keyFile, "graylog@example.com", SCOPE, TOKEN_URL))
                .isInstanceOf(MessagingException.class)
                .hasMessage(f("Google service account key file <%s> is not a valid service account key", keyFile));
    }

    @Test
    void acceptsKeyFileWithByteOrderMark() throws Exception {
        final ServiceAccount serviceAccount = ServiceAccount.write(tempDir);
        Files.writeString(serviceAccount.keyFile(), "﻿" + Files.readString(serviceAccount.keyFile()));

        final Jws<Claims> jws = parse(assertion.create(serviceAccount.keyFile(), "graylog@example.com", SCOPE, TOKEN_URL),
                serviceAccount.keyPair());

        assertThat(jws.getPayload().getIssuer()).isEqualTo(ServiceAccount.CLIENT_EMAIL);
    }

    @Test
    void failsForOtherCredentialTypes() throws Exception {
        final ServiceAccount serviceAccount = ServiceAccount.write(tempDir, fields -> fields.put("type", "authorized_user"));

        assertThatThrownBy(() -> assertion.create(serviceAccount.keyFile(), "graylog@example.com", SCOPE, TOKEN_URL))
                .isInstanceOf(MessagingException.class)
                .hasMessage(f("Google service account key file <%s> has type <authorized_user> instead of <service_account>",
                        serviceAccount.keyFile()));
    }

    @Test
    void failsForMissingFields() throws Exception {
        final ServiceAccount serviceAccount = ServiceAccount.write(tempDir, fields -> {
            fields.remove("client_email");
            fields.remove("private_key");
        });

        assertThatThrownBy(() -> assertion.create(serviceAccount.keyFile(), "graylog@example.com", SCOPE, TOKEN_URL))
                .isInstanceOf(MessagingException.class)
                .hasMessage(f("Google service account key file <%s> does not contain: client_email, private_key",
                        serviceAccount.keyFile()));
    }

    @Test
    void failsForInvalidPrivateKey() throws Exception {
        final ServiceAccount serviceAccount = ServiceAccount.write(tempDir, fields -> fields.put("private_key",
                "-----BEGIN PRIVATE KEY-----\nbm90IGEga2V5\n-----END PRIVATE KEY-----\n"));

        assertThatThrownBy(() -> assertion.create(serviceAccount.keyFile(), "graylog@example.com", SCOPE, TOKEN_URL))
                .isInstanceOf(MessagingException.class)
                .hasMessageContaining(serviceAccount.keyFile().toString())
                .hasMessageNotContaining("bm90IGEga2V5");
    }

    @Test
    void failsForPrivateKeyWithInvalidBase64() throws Exception {
        final ServiceAccount serviceAccount = ServiceAccount.write(tempDir, fields -> fields.put("private_key",
                "-----BEGIN PRIVATE KEY-----\nnot!valid!base64\n-----END PRIVATE KEY-----\n"));

        assertThatThrownBy(() -> assertion.create(serviceAccount.keyFile(), "graylog@example.com", SCOPE, TOKEN_URL))
                .isInstanceOf(MessagingException.class)
                .hasMessage(f("Failed to parse the private key in Google service account key file <%s>", serviceAccount.keyFile()));
    }

    @Test
    void failsForFieldsOfWrongTypeWithoutQuotingTheFile() throws Exception {
        final ServiceAccount serviceAccount = ServiceAccount.write(tempDir, fields -> fields.put("private_key",
                Map.of("secret", "secret-key-material")));

        assertThatThrownBy(() -> assertion.create(serviceAccount.keyFile(), "graylog@example.com", SCOPE, TOKEN_URL))
                .isInstanceOf(MessagingException.class)
                .hasMessageStartingWith(f("Google service account key file <%s> is not a valid service account key (line 1, column",
                        serviceAccount.keyFile()))
                .hasMessageNotContaining("secret-key-material");
    }

    @Test
    void failsForBinaryKeyFile() throws Exception {
        final Path keyFile = Files.write(tempDir.resolve("key.p12"), new byte[]{0x30, (byte) 0x82, (byte) 0xff, (byte) 0xfe});

        assertThatThrownBy(() -> assertion.create(keyFile, "graylog@example.com", SCOPE, TOKEN_URL))
                .isInstanceOf(MessagingException.class)
                .hasMessage(f("Google service account key file <%s> is not a UTF-8 encoded JSON key file. "
                        + "Save it as UTF-8, or create a JSON key if it is a P12 key (P12 keys are not supported)", keyFile));
    }

    @Test
    void failsForUtf16KeyFile() throws Exception {
        final ServiceAccount serviceAccount = ServiceAccount.write(tempDir);
        // Notepad's "Unicode" encoding: UTF-16 little endian with a byte order mark
        Files.writeString(serviceAccount.keyFile(), "﻿" + Files.readString(serviceAccount.keyFile()), StandardCharsets.UTF_16LE);

        assertThatThrownBy(() -> assertion.create(serviceAccount.keyFile(), "graylog@example.com", SCOPE, TOKEN_URL))
                .isInstanceOf(MessagingException.class)
                .hasMessageContaining("is not a UTF-8 encoded JSON key file");
    }

    @Test
    void readsKeyFileForEveryAssertion() throws Exception {
        final ServiceAccount first = ServiceAccount.write(tempDir);
        parse(assertion.create(first.keyFile(), "graylog@example.com", SCOPE, TOKEN_URL), first.keyPair());

        final ServiceAccount renewed = ServiceAccount.write(tempDir);

        parse(assertion.create(renewed.keyFile(), "graylog@example.com", SCOPE, TOKEN_URL), renewed.keyPair());
    }

    private static Jws<Claims> parse(String assertion, KeyPair keyPair) {
        return Jwts.parser()
                .verifyWith(keyPair.getPublic())
                .clock(() -> Date.from(NOW))
                .build()
                .parseSignedClaims(assertion);
    }

    /**
     * A service account key file in the format the Google Cloud console creates.
     */
    record ServiceAccount(KeyPair keyPair, Path keyFile) {
        static final String CLIENT_EMAIL = "graylog-smtp@example-project.iam.gserviceaccount.com";
        static final String PRIVATE_KEY_ID = "0123456789abcdef0123456789abcdef01234567";

        interface Customizer {
            void customize(Map<String, Object> fields);
        }

        static ServiceAccount write(Path dir) throws Exception {
            return write(dir, fields -> {});
        }

        static ServiceAccount write(Path dir, Customizer customizer) throws Exception {
            final KeyPair keyPair = rsaKeyPair();
            final Map<String, Object> fields = new LinkedHashMap<>();
            fields.put("type", "service_account");
            fields.put("project_id", "example-project");
            fields.put("private_key_id", PRIVATE_KEY_ID);
            fields.put("private_key", pkcs8Pem(keyPair.getPrivate()));
            fields.put("client_email", CLIENT_EMAIL);
            fields.put("client_id", "123456789012345678901");
            fields.put("auth_uri", "https://accounts.google.com/o/oauth2/auth");
            fields.put("token_uri", "https://oauth2.googleapis.com/token");
            fields.put("universe_domain", "googleapis.com");
            customizer.customize(fields);
            final Path keyFile = dir.resolve("service-account.json");
            Files.writeString(keyFile, OBJECT_MAPPER.writeValueAsString(fields));
            return new ServiceAccount(keyPair, keyFile);
        }

        private static KeyPair rsaKeyPair() throws NoSuchAlgorithmException {
            final KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(2048);
            return generator.generateKeyPair();
        }

        private static String pkcs8Pem(PrivateKey privateKey) {
            return "-----BEGIN PRIVATE KEY-----\n"
                    + Base64.getMimeEncoder(64, "\n".getBytes(StandardCharsets.US_ASCII))
                    .encodeToString(privateKey.getEncoded())
                    + "\n-----END PRIVATE KEY-----\n";
        }
    }
}
