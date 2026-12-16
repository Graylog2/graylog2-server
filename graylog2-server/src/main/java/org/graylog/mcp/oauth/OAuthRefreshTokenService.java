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

import com.mongodb.MongoException;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.model.IndexModel;
import com.mongodb.client.model.IndexOptions;
import com.mongodb.client.model.Indexes;
import com.mongodb.client.model.Updates;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.graylog2.database.MongoCollections;
import org.graylog2.database.utils.MongoUtils;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.TimeUnit;

import static com.mongodb.client.model.Filters.and;
import static com.mongodb.client.model.Filters.eq;

@Singleton
public class OAuthRefreshTokenService {
    public static final String COLLECTION_NAME = "mcp_oauth_refresh_tokens";

    private final MongoCollection<OAuthRefreshToken> collection;

    @Inject
    public OAuthRefreshTokenService(MongoCollections mongoCollections) {
        this.collection = mongoCollections.nonEntityCollection(COLLECTION_NAME, OAuthRefreshToken.class);
        collection.createIndexes(List.of(
                new IndexModel(Indexes.ascending(OAuthRefreshToken.FIELD_USERNAME, OAuthRefreshToken.FIELD_CLIENT_REF)),
                new IndexModel(Indexes.ascending(OAuthRefreshToken.FIELD_EXPIRES_AT), new IndexOptions().expireAfter(0L, TimeUnit.SECONDS))
        ));
    }

    public void create(OAuthRefreshToken token) {
        collection.insertOne(token);
    }

    /**
     * Creates the token unless a token with the same hash already exists.
     */
    public void createIfAbsent(OAuthRefreshToken token) {
        try {
            collection.insertOne(token);
        } catch (MongoException e) {
            if (!MongoUtils.isDuplicateKeyError(e)) {
                throw e;
            }
        }
    }

    public Optional<OAuthRefreshToken> findByHash(String tokenHash) {
        return Optional.ofNullable(collection.find(eq(OAuthRefreshToken.FIELD_ID, tokenHash)).first());
    }

    /**
     * Atomically marks an unused token as used and removes the fields only an unused token needs.
     *
     * @return the token as it was before, empty if it doesn't exist or was already used
     */
    public Optional<OAuthRefreshToken> markUsed(String tokenHash, Instant usedAt) {
        return Optional.ofNullable(collection.findOneAndUpdate(
                and(eq(OAuthRefreshToken.FIELD_ID, tokenHash), eq(OAuthRefreshToken.FIELD_USED_AT, null)),
                Updates.combine(
                        Updates.set(OAuthRefreshToken.FIELD_USED_AT, Date.from(usedAt)),
                        Updates.unset(OAuthRefreshToken.FIELD_CLIENT_ID),
                        Updates.unset(OAuthRefreshToken.FIELD_ACCESS_TOKEN_ID),
                        Updates.unset(OAuthRefreshToken.FIELD_CREATED_AT)
                )
        ));
    }

    public List<OAuthRefreshToken> findActiveByUsername(String username) {
        return collection.find(and(eq(OAuthRefreshToken.FIELD_USERNAME, username), eq(OAuthRefreshToken.FIELD_USED_AT, null)))
                .into(new ArrayList<>());
    }

    public long deleteByUsernameAndClientId(String username, String clientId) {
        return deleteByUsernameAndClientRef(username, OAuthRefreshToken.clientRef(clientId));
    }

    public long deleteByUsernameAndClientRef(String username, String clientRef) {
        return collection.deleteMany(and(
                eq(OAuthRefreshToken.FIELD_USERNAME, username),
                eq(OAuthRefreshToken.FIELD_CLIENT_REF, clientRef)
        )).getDeletedCount();
    }

    /**
     * Used tokens don't store the client ID, so it is resolved from the unused token of the same grant.
     */
    public Optional<String> findClientIdOfGrant(String username, String clientRef) {
        return Optional.ofNullable(collection.find(and(
                        eq(OAuthRefreshToken.FIELD_USERNAME, username),
                        eq(OAuthRefreshToken.FIELD_CLIENT_REF, clientRef),
                        eq(OAuthRefreshToken.FIELD_USED_AT, null)
                )).first())
                .map(OAuthRefreshToken::clientId);
    }
}
