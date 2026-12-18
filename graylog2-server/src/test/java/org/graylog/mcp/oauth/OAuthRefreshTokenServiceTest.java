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
package org.graylog.mcp.oauth;

import org.bson.Document;
import org.graylog.testing.mongodb.MongoDBExtension;
import org.graylog.testing.mongodb.MongoDBTestService;
import org.graylog2.bindings.providers.MongoJackObjectMapperProvider;
import org.graylog2.database.MongoCollections;
import org.graylog2.shared.bindings.providers.ObjectMapperProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

import static org.assertj.core.api.Assertions.assertThat;

@ExtendWith(MongoDBExtension.class)
class OAuthRefreshTokenServiceTest {
    private static final Instant NOW = Instant.now().truncatedTo(ChronoUnit.MILLIS);
    private static final String CLIENT_ID = "mcp1.client";

    private MongoDBTestService mongodb;
    private OAuthRefreshTokenService service;

    @BeforeEach
    void setUp(MongoDBTestService mongodb) {
        this.mongodb = mongodb;
        service = new OAuthRefreshTokenService(new MongoCollections(
                new MongoJackObjectMapperProvider(new ObjectMapperProvider().get()), mongodb.mongoConnection()));
    }

    @Test
    void storesTokenHashAsId() {
        service.create(token("hash"));

        assertThat(rawDocument("hash")).containsEntry("client_id", CLIENT_ID).doesNotContainKey("token_hash");
        assertThat(service.findByHash("hash")).hasValue(token("hash"));
    }

    @Test
    void createIfAbsentKeepsExistingToken() {
        service.create(token("hash"));

        service.createIfAbsent(OAuthRefreshToken.unused("hash", "mcp1.other", "user-id", "jane", null, "other", NOW, NOW));

        assertThat(service.findByHash("hash")).hasValue(token("hash"));
    }

    @Test
    void markUsedRemovesFieldsOnlyUnusedTokensNeed() {
        service.create(token("hash"));

        assertThat(service.markUsed("hash", NOW)).hasValue(token("hash"));
        assertThat(service.markUsed("hash", NOW)).isEmpty();

        final OAuthRefreshToken used = service.findByHash("hash").orElseThrow();
        assertThat(used.usedAt()).isEqualTo(NOW);
        assertThat(used.clientId()).isNull();
        assertThat(used.accessTokenId()).isNull();
        assertThat(used.createdAt()).isNull();
        assertThat(used.isIssuedTo(CLIENT_ID)).isTrue();
        assertThat(used.userId()).isEqualTo("user-id");
        assertThat(used.resource()).isEqualTo("https://graylog.example.com/api/mcp");
    }

    @Test
    void listsOnlyUnusedTokensAsActive() {
        service.create(token("used"));
        service.create(token("unused"));
        service.markUsed("used", NOW);

        assertThat(service.findActiveByUsername("jane")).extracting(OAuthRefreshToken::tokenHash).containsExactly("unused");
    }

    @Test
    void deletesUsedAndUnusedTokensOfClient() {
        service.create(token("used"));
        service.create(token("unused"));
        service.markUsed("used", NOW);
        service.create(OAuthRefreshToken.unused("other-client", "mcp1.other", "user-id", "jane", null, "other", NOW, NOW.plus(Duration.ofDays(1))));

        assertThat(service.deleteByUsernameAndClientId("jane", CLIENT_ID)).isEqualTo(2);
        assertThat(service.findByHash("other-client")).isPresent();
    }

    @Test
    void findsClientIdOfGrantFromUnusedToken() {
        service.create(token("used"));
        service.markUsed("used", NOW);

        assertThat(service.findClientIdOfGrant("jane", OAuthRefreshToken.clientRef(CLIENT_ID))).isEmpty();

        service.create(token("unused"));

        assertThat(service.findClientIdOfGrant("jane", OAuthRefreshToken.clientRef(CLIENT_ID))).contains(CLIENT_ID);
        assertThat(service.findClientIdOfGrant("john", OAuthRefreshToken.clientRef(CLIENT_ID))).isEmpty();
    }

    private OAuthRefreshToken token(String hash) {
        return OAuthRefreshToken.unused(hash, CLIENT_ID, "user-id", "jane", "https://graylog.example.com/api/mcp",
                "access-token-id", NOW, NOW.plus(Duration.ofDays(1)));
    }

    private Document rawDocument(String hash) {
        return mongodb.mongoCollection(OAuthRefreshTokenService.COLLECTION_NAME).find(new Document("_id", hash)).first();
    }
}
