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

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.google.common.hash.Hashing;
import jakarta.annotation.Nullable;
import org.graylog2.jackson.MongoInstantDeserializer;
import org.graylog2.jackson.MongoInstantSerializer;
import org.mongojack.Id;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;

/**
 * A refresh token. Refresh tokens are rotated on every use. Used tokens are kept until they expire to detect their
 * reuse, without the fields only an unused token needs.
 *
 * @param tokenHash     the SHA-256 hash of the token, stored as document ID
 * @param clientRef     identifies the client in less space than the client ID, see {@link #clientRef(String)}
 * @param clientId      the client the token was issued to. Only present while unused.
 * @param accessTokenId the access token issued together with this token. Only present while unused, it is deleted
 *                      when this token is rotated.
 * @param usedAt        when this token was exchanged. Presenting it again after a grace period revokes all tokens of
 *                      the client for the user.
 * @param createdAt     only present while unused
 */
public record OAuthRefreshToken(
        @Id @JsonProperty(FIELD_ID) String tokenHash,
        @JsonProperty(FIELD_CLIENT_REF) String clientRef,
        @Nullable @JsonProperty(FIELD_CLIENT_ID) String clientId,
        @JsonProperty(FIELD_USER_ID) String userId,
        @JsonProperty(FIELD_USERNAME) String username,
        @Nullable @JsonProperty(FIELD_RESOURCE) String resource,
        @Nullable @JsonProperty(FIELD_ACCESS_TOKEN_ID) String accessTokenId,
        @Nullable
        @JsonSerialize(using = MongoInstantSerializer.class)
        @JsonDeserialize(using = MongoInstantDeserializer.class)
        @JsonProperty(FIELD_USED_AT) Instant usedAt,
        @Nullable
        @JsonSerialize(using = MongoInstantSerializer.class)
        @JsonDeserialize(using = MongoInstantDeserializer.class)
        @JsonProperty(FIELD_CREATED_AT) Instant createdAt,
        @JsonSerialize(using = MongoInstantSerializer.class)
        @JsonDeserialize(using = MongoInstantDeserializer.class)
        @JsonProperty(FIELD_EXPIRES_AT) Instant expiresAt
) {
    public static final String FIELD_ID = "_id";
    public static final String FIELD_CLIENT_REF = "client_ref";
    public static final String FIELD_CLIENT_ID = "client_id";
    public static final String FIELD_USER_ID = "user_id";
    public static final String FIELD_USERNAME = "username";
    public static final String FIELD_RESOURCE = "resource";
    public static final String FIELD_ACCESS_TOKEN_ID = "access_token_id";
    public static final String FIELD_USED_AT = "used_at";
    public static final String FIELD_CREATED_AT = "created_at";
    public static final String FIELD_EXPIRES_AT = "expires_at";

    public static OAuthRefreshToken unused(String tokenHash, String clientId, String userId, String username,
                                           @Nullable String resource, String accessTokenId, Instant createdAt, Instant expiresAt) {
        return new OAuthRefreshToken(tokenHash, clientRef(clientId), clientId, userId, username, resource, accessTokenId,
                null, createdAt, expiresAt);
    }

    /**
     * Client IDs carry the client's registration and take a few hundred bytes. Used tokens and the indexes store
     * this hash instead.
     */
    public static String clientRef(String clientId) {
        return Base64.getUrlEncoder().withoutPadding()
                .encodeToString(Hashing.sha256().hashString(clientId, StandardCharsets.UTF_8).asBytes());
    }

    public boolean isIssuedTo(String clientId) {
        return clientRef.equals(clientRef(clientId));
    }
}
