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

import jakarta.annotation.Nullable;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.apache.commons.lang3.StringUtils;
import org.graylog.mcp.config.McpConfiguration;
import org.graylog.security.GranteeAuthorizer;
import org.graylog2.audit.AuditActor;
import org.graylog2.audit.AuditEventSender;
import org.graylog2.plugin.cluster.ClusterConfigService;
import org.graylog2.plugin.database.users.User;
import org.graylog2.security.AccessToken;
import org.graylog2.security.AccessTokenService;
import org.graylog2.shared.security.RestPermissions;
import org.graylog2.shared.users.UserService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.threeten.extra.PeriodDuration;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.apache.commons.lang3.StringUtils.isBlank;
import static org.graylog.mcp.oauth.OAuthException.ACCESS_DENIED;
import static org.graylog.mcp.oauth.OAuthException.INVALID_CLIENT_METADATA;
import static org.graylog.mcp.oauth.OAuthException.INVALID_GRANT;
import static org.graylog.mcp.oauth.OAuthException.INVALID_REDIRECT_URI;
import static org.graylog.mcp.oauth.OAuthException.INVALID_REQUEST;
import static org.graylog.mcp.oauth.OAuthException.INVALID_TARGET;
import static org.graylog.mcp.oauth.OAuthException.UNSUPPORTED_RESPONSE_TYPE;
import static org.graylog2.audit.AuditEventTypes.MCP_OAUTH_AUTHORIZATION_DENY;
import static org.graylog2.audit.AuditEventTypes.MCP_OAUTH_AUTHORIZATION_GRANT;
import static org.graylog2.audit.AuditEventTypes.MCP_OAUTH_AUTHORIZATION_REVOKE;
import static org.graylog2.audit.AuditEventTypes.MCP_OAUTH_REFRESH_TOKEN_REUSE;
import static org.graylog2.audit.AuditEventTypes.MCP_OAUTH_TOKEN_ISSUE;
import static org.graylog2.audit.AuditEventTypes.MCP_OAUTH_TOKEN_REFRESH;
import static org.graylog2.audit.AuditEventTypes.MCP_OAUTH_TOKEN_REVOKE;
import static org.graylog2.shared.utilities.StringUtils.f;

/**
 * OAuth 2.1 authorization server for MCP clients, following the MCP authorization specification.
 * <p>
 * Only public clients using the authorization code grant with PKCE ({@code S256}) are supported. Issued access tokens
 * are regular Graylog access tokens linked to the OAuth client.
 */
@Singleton
public class McpOAuthService {
    private static final Logger LOG = LoggerFactory.getLogger(McpOAuthService.class);

    public static final String RESPONSE_TYPE_CODE = "code";
    public static final String GRANT_TYPE_AUTHORIZATION_CODE = "authorization_code";
    public static final String GRANT_TYPE_REFRESH_TOKEN = "refresh_token";
    private static final Set<String> SUPPORTED_GRANT_TYPES = Set.of(GRANT_TYPE_AUTHORIZATION_CODE, GRANT_TYPE_REFRESH_TOKEN);
    public static final String CODE_CHALLENGE_METHOD_S256 = "S256";
    public static final String TOKEN_ENDPOINT_AUTH_METHOD_NONE = "none";

    static final Duration AUTHORIZATION_CODE_TTL = Duration.ofMinutes(1);
    // Lets clients refresh concurrently without being taken for a replay
    static final Duration REFRESH_TOKEN_REUSE_GRACE_PERIOD = Duration.ofSeconds(30);
    // Longer than the grace period, so refreshes that started within it still find their token
    static final Duration USED_REFRESH_TOKEN_RETENTION = REFRESH_TOKEN_REUSE_GRACE_PERIOD.multipliedBy(2);
    private static final int MAX_REDIRECT_URIS = 10;
    private static final int MAX_CLIENT_NAME_LENGTH = 100;
    private static final String DEFAULT_CLIENT_NAME = "Unnamed MCP client";
    private static final String SUCCESSOR_KEY_LABEL = "graylog-mcp-oauth-refresh-token-successor";

    private final OAuthClientIds clientIds;
    private final OAuthAuthorizationCodeService codeService;
    private final OAuthRefreshTokenService refreshTokenService;
    private final AccessTokenService accessTokenService;
    private final McpOAuthKeys keys;
    private final UserService userService;
    private final GranteeAuthorizer.Factory granteeAuthorizerFactory;
    private final AuditEventSender auditEventSender;
    private final ClusterConfigService clusterConfigService;
    private final Clock clock;

    @Inject
    public McpOAuthService(OAuthClientIds clientIds,
                           OAuthAuthorizationCodeService codeService,
                           OAuthRefreshTokenService refreshTokenService,
                           AccessTokenService accessTokenService,
                           McpOAuthKeys keys,
                           UserService userService,
                           GranteeAuthorizer.Factory granteeAuthorizerFactory,
                           AuditEventSender auditEventSender,
                           ClusterConfigService clusterConfigService,
                           Clock clock) {
        this.clientIds = clientIds;
        this.codeService = codeService;
        this.refreshTokenService = refreshTokenService;
        this.accessTokenService = accessTokenService;
        this.keys = keys;
        this.userService = userService;
        this.granteeAuthorizerFactory = granteeAuthorizerFactory;
        this.auditEventSender = auditEventSender;
        this.clusterConfigService = clusterConfigService;
        this.clock = clock;
    }

    public McpConfiguration config() {
        return clusterConfigService.getOrDefault(McpConfiguration.class, McpConfiguration.DEFAULT_VALUES);
    }

    public boolean oauthAvailable() {
        return config().oauthAvailable();
    }

    public Optional<String> oauthUnavailableReason() {
        return config().oauthUnavailableReason();
    }

    public record ClientRegistrationRequest(List<String> redirectUris,
                                            @Nullable String clientName,
                                            @Nullable String clientUri,
                                            @Nullable List<String> grantTypes,
                                            @Nullable List<String> responseTypes) {}

    public record AuthorizationRequest(OAuthClient client,
                                       String redirectUri,
                                       String codeChallenge,
                                       @Nullable String state,
                                       @Nullable String resource) {}

    public record TokenResponse(String accessToken, long expiresIn, String refreshToken) {}

    public record Grant(String clientId, String clientName, Instant lastRefreshedAt, Instant expiresAt) {}

    /**
     * Dynamic client registration (RFC 7591). All clients are registered as public clients. Nothing is stored, the
     * client ID carries the registration.
     */
    public OAuthClient registerClient(ClientRegistrationRequest request) {
        final List<String> redirectUris = Optional.ofNullable(request.redirectUris()).orElse(List.of());
        if (redirectUris.isEmpty() || redirectUris.size() > MAX_REDIRECT_URIS) {
            throw OAuthException.of(INVALID_REDIRECT_URI, f("Between 1 and %d redirect URIs are required", MAX_REDIRECT_URIS));
        }
        final List<String> allowedRedirectUris = config().oauthAllowedRedirectUris();
        for (final String redirectUri : redirectUris) {
            if (!RedirectUriPolicy.isAllowed(redirectUri, allowedRedirectUris)) {
                throw OAuthException.of(INVALID_REDIRECT_URI, f("Redirect URI <%s> is not allowed", redirectUri));
            }
        }
        if (request.grantTypes() != null && !request.grantTypes().stream().allMatch(type -> type != null && SUPPORTED_GRANT_TYPES.contains(type))) {
            throw OAuthException.of(INVALID_CLIENT_METADATA, "Only the authorization_code and refresh_token grant types are supported");
        }
        if (request.responseTypes() != null && !request.responseTypes().stream().allMatch(RESPONSE_TYPE_CODE::equals)) {
            throw OAuthException.of(INVALID_CLIENT_METADATA, "Only the code response type is supported");
        }
        final OAuthClient client = clientIds.issue(sanitizeClientName(request.clientName()), request.clientUri(), redirectUris, Instant.now(clock))
                .orElseThrow(() -> OAuthException.of(INVALID_CLIENT_METADATA, "The client metadata is too large"));
        LOG.debug("Registered OAuth client <{}> with redirect URIs {}", client.clientName(), redirectUris);
        return client;
    }

    /**
     * Validates an authorization request. Errors about the client or redirect URI must not be redirected to the client.
     */
    public AuthorizationRequest validateAuthorizationRequest(@Nullable String clientId,
                                                             @Nullable String redirectUri,
                                                             @Nullable String responseType,
                                                             @Nullable String codeChallenge,
                                                             @Nullable String codeChallengeMethod,
                                                             @Nullable String state,
                                                             @Nullable String resource) {
        if (isBlank(clientId)) {
            throw OAuthException.of(INVALID_REQUEST, "Missing client_id");
        }
        final OAuthClient client = clientIds.decode(clientId)
                .orElseThrow(() -> OAuthException.invalidClient("Unknown client"));
        final String effectiveRedirectUri = resolveRedirectUri(client, redirectUri, config().oauthAllowedRedirectUris());
        try {
            validateAuthorizationParameters(responseType, codeChallenge, codeChallengeMethod, resource);
        } catch (OAuthException e) {
            throw e.redirectTo(effectiveRedirectUri);
        }
        return new AuthorizationRequest(client, effectiveRedirectUri, codeChallenge, state, isBlank(resource) ? null : resource);
    }

    private static void validateAuthorizationParameters(@Nullable String responseType,
                                                        @Nullable String codeChallenge,
                                                        @Nullable String codeChallengeMethod,
                                                        @Nullable String resource) {
        if (!RESPONSE_TYPE_CODE.equals(responseType)) {
            throw OAuthException.of(UNSUPPORTED_RESPONSE_TYPE, "Only the code response type is supported");
        }
        if (codeChallenge == null || !OAuthTokens.isValidCodeChallenge(codeChallenge)) {
            throw OAuthException.of(INVALID_REQUEST, "A valid PKCE code_challenge is required");
        }
        if (!CODE_CHALLENGE_METHOD_S256.equals(codeChallengeMethod)) {
            throw OAuthException.of(INVALID_REQUEST, "Only the S256 code_challenge_method is supported");
        }
        if (!isBlank(resource) && !McpOAuthUrls.isMcpResource(resource)) {
            throw OAuthException.of(INVALID_TARGET, "The requested resource is not the MCP endpoint");
        }
    }

    /**
     * Builds the redirect for an authorization request error that can be reported to the client.
     */
    public static Optional<String> errorRedirect(OAuthException e, @Nullable String state, String issuer) {
        return e.redirectUri().map(uri -> errorRedirectUri(uri, e.error(), e.description(), state, issuer));
    }

    /**
     * Records the user's consent and returns the redirect URI carrying the authorization code.
     */
    public String approve(AuthorizationRequest request, User user, String issuer) {
        final String code = OAuthTokens.generate();
        codeService.create(new OAuthAuthorizationCode(
                null,
                OAuthTokens.hash(code),
                request.client().clientId(),
                user.getId(),
                request.redirectUri(),
                request.codeChallenge(),
                request.resource(),
                Instant.now(clock).plus(AUTHORIZATION_CODE_TTL)
        ));
        auditEventSender.success(AuditActor.user(user), MCP_OAUTH_AUTHORIZATION_GRANT, clientContext(request.client()));

        final Map<String, String> params = new LinkedHashMap<>();
        params.put("code", code);
        return clientRedirect(request.redirectUri(), params, request.state(), issuer);
    }

    public String deny(AuthorizationRequest request, User user, String issuer) {
        auditEventSender.success(AuditActor.user(user), MCP_OAUTH_AUTHORIZATION_DENY, clientContext(request.client()));
        return errorRedirectUri(request.redirectUri(), ACCESS_DENIED, "The user denied the request", request.state(), issuer);
    }

    public TokenResponse exchangeAuthorizationCode(@Nullable String clientId,
                                                   @Nullable String code,
                                                   @Nullable String redirectUri,
                                                   @Nullable String codeVerifier,
                                                   @Nullable String resource) {
        final OAuthClient client = loadClient(clientId);
        if (isBlank(code) || isBlank(codeVerifier)) {
            throw OAuthException.of(INVALID_REQUEST, "Missing code or code_verifier");
        }
        final OAuthAuthorizationCode authorizationCode = codeService.consume(OAuthTokens.hash(code))
                .orElseThrow(() -> OAuthException.of(INVALID_GRANT, "Invalid authorization code"));

        if (authorizationCode.expiresAt().isBefore(Instant.now(clock))) {
            throw OAuthException.of(INVALID_GRANT, "Authorization code expired");
        }
        if (!authorizationCode.clientId().equals(client.clientId())) {
            throw OAuthException.of(INVALID_GRANT, "Authorization code was issued to another client");
        }
        if (!isBlank(redirectUri) && !RedirectUriPolicy.resolve(authorizationCode.redirectUri(), redirectUri)
                .filter(authorizationCode.redirectUri()::equals).isPresent()) {
            throw OAuthException.of(INVALID_GRANT, "redirect_uri does not match the authorization request");
        }
        if (!OAuthTokens.verifyPkce(codeVerifier, authorizationCode.codeChallenge())) {
            throw OAuthException.of(INVALID_GRANT, "PKCE verification failed");
        }
        final String effectiveResource = validateResource(resource, authorizationCode.resource());
        final User user = loadAuthorizedUser(authorizationCode.userId());

        final TokenResponse response = issueTokens(client, user, effectiveResource);
        auditEventSender.success(AuditActor.user(user), MCP_OAUTH_TOKEN_ISSUE, clientContext(client));
        return response;
    }

    public TokenResponse refresh(@Nullable String clientId,
                                 @Nullable String refreshToken,
                                 @Nullable String resource) {
        final OAuthClient client = loadClient(clientId);
        if (isBlank(refreshToken)) {
            throw OAuthException.of(INVALID_REQUEST, "Missing refresh_token");
        }
        final String tokenHash = OAuthTokens.hash(refreshToken);
        final Instant now = Instant.now(clock);
        final OAuthRefreshToken token = refreshTokenService.findByHash(tokenHash)
                .orElseThrow(() -> OAuthException.of(INVALID_GRANT, "Invalid refresh token"));
        ensureNotReplayed(token, now);

        if (!token.clientId().equals(client.clientId())) {
            throw OAuthException.of(INVALID_GRANT, "Refresh token was issued to another client");
        }
        if (token.expiresAt().isBefore(now)) {
            throw OAuthException.of(INVALID_GRANT, "Refresh token expired");
        }
        final String effectiveResource = validateResource(resource, token.resource());
        final User user = loadAuthorizedUser(token.userId());

        // Only consume the token once the refresh is going to succeed, so rejected refreshes can be retried
        final TokenResponse response = rotateTokens(token, refreshToken, client, user, effectiveResource, now);
        // Revocations delete the used token too, so its absence means a revocation might have missed the new tokens
        if (refreshTokenService.findByHash(tokenHash).isEmpty()) {
            revokeTokens(token.username(), token.clientId());
            throw OAuthException.of(INVALID_GRANT, "Authorization was revoked");
        }
        if (token.accessTokenId() != null) {
            // Not destroy(), its deletion event would revoke the whole grant
            accessTokenService.deleteById(token.accessTokenId());
        }
        auditEventSender.success(AuditActor.user(user), MCP_OAUTH_TOKEN_REFRESH, clientContext(client));
        return response;
    }

    /**
     * Token revocation (RFC 7009). Unknown tokens are ignored.
     */
    public void revoke(@Nullable String clientId, @Nullable String token) {
        if (isBlank(clientId) || isBlank(token)) {
            throw OAuthException.of(INVALID_REQUEST, "Missing client_id or token");
        }
        final Optional<OAuthRefreshToken> refreshToken = refreshTokenService.findByHash(OAuthTokens.hash(token));
        if (refreshToken.isPresent()) {
            if (refreshToken.get().clientId().equals(clientId)) {
                revokeTokens(refreshToken.get().username(), clientId);
                auditEventSender.success(AuditActor.user(refreshToken.get().username()), MCP_OAUTH_TOKEN_REVOKE, Map.of("client_id", clientId));
            }
            return;
        }
        accessTokenService.deleteForOAuthClient(token, clientId).ifPresent(deleted ->
                auditEventSender.success(AuditActor.user(deleted.getUserName()), MCP_OAUTH_TOKEN_REVOKE, Map.of("client_id", clientId)));
    }

    public List<Grant> grantsForUser(String username) {
        final Map<String, OAuthRefreshToken> latestByClient = refreshTokenService.findActiveByUsername(username).stream()
                .filter(token -> token.expiresAt().isAfter(Instant.now(clock)))
                .collect(Collectors.toMap(OAuthRefreshToken::clientId, Function.identity(),
                        (a, b) -> a.createdAt().isAfter(b.createdAt()) ? a : b));
        return latestByClient.values().stream()
                .map(token -> new Grant(token.clientId(), clientName(token.clientId()), token.createdAt(), token.expiresAt()))
                .sorted(Comparator.comparing(Grant::lastRefreshedAt).reversed())
                .toList();
    }

    public boolean revokeGrant(User user, String clientId) {
        final boolean revoked = revokeTokens(user.getName(), clientId) > 0;
        if (revoked) {
            auditEventSender.success(AuditActor.user(user), MCP_OAUTH_AUTHORIZATION_REVOKE, Map.of("client_id", clientId));
        }
        return revoked;
    }

    /**
     * Revokes the grant of a client whose access token a user deleted in the token management.
     */
    public void revokeGrantOfDeletedAccessToken(String username, String clientId) {
        if (revokeTokens(username, clientId) > 0) {
            LOG.info("Access token of OAuth client <{}> for user <{}> was deleted, revoked its authorization.", clientId, username);
        }
    }

    private TokenResponse issueTokens(OAuthClient client, User user, @Nullable String resource) {
        final AccessToken accessToken = createAccessToken(client, user);
        final String refreshToken = OAuthTokens.generate();
        final String familyId = OAuthTokens.generate();
        refreshTokenService.create(newRefreshToken(refreshToken, familyId, client, user, resource, Instant.now(clock), accessToken.getId()));
        return new TokenResponse(accessToken.getToken(), config().oauthAccessTokenTtl().toSeconds(), refreshToken);
    }

    private AccessToken createAccessToken(OAuthClient client, User user) {
        return accessTokenService.create(
                user.getName(),
                f("MCP: %s", client.clientName()),
                PeriodDuration.of(config().oauthAccessTokenTtl()),
                client.clientId()
        );
    }

    private OAuthRefreshToken newRefreshToken(String refreshToken, @Nullable String familyId, OAuthClient client, User user,
                                              @Nullable String resource, Instant now, String accessTokenId) {
        return new OAuthRefreshToken(
                null,
                OAuthTokens.hash(refreshToken),
                client.clientId(),
                familyId,
                user.getId(),
                user.getName(),
                resource,
                accessTokenId,
                null,
                now,
                now.plus(config().oauthRefreshTokenTtl())
        );
    }

    /**
     * Exchanges a refresh token for a new access token and its successor. The successor is derived from the refresh
     * token, so refreshes within the grace period get the same one and a grant never forks into parallel token chains
     * that would escape replay detection or revocation. Each refresh gets a new access token.
     * <p>
     * Used tokens of a family are deleted once they were used longer ago than {@link #USED_REFRESH_TOKEN_RETENTION},
     * except the one just exchanged, which is kept to detect its reuse. Presenting a deleted token fails without
     * revoking the grant.
     */
    private TokenResponse rotateTokens(OAuthRefreshToken token, String presentedToken, OAuthClient client, User user, @Nullable String resource, Instant now) {
        final String successor = successorOf(presentedToken);
        final AccessToken accessToken = createAccessToken(client, user);
        try {
            if (token.usedAt() == null) {
                // Stored before marking the token used, so the successor exists before any concurrent refresh can return it
                refreshTokenService.createIfAbsent(newRefreshToken(successor, token.familyId(), client, user, resource, now, accessToken.getId()));
                if (refreshTokenService.markUsed(token.tokenHash(), now).isPresent()) {
                    if (token.familyId() != null) {
                        refreshTokenService.deleteUsedOfFamilyBefore(token.familyId(), now.minus(USED_REFRESH_TOKEN_RETENTION));
                    }
                } else {
                    refreshTokenService.findByHash(token.tokenHash()).ifPresent(used -> ensureNotReplayed(used, now));
                }
            }
            if (refreshTokenService.findByHash(OAuthTokens.hash(successor)).isEmpty()) {
                throw OAuthException.of(INVALID_GRANT, "Invalid refresh token");
            }
            return new TokenResponse(accessToken.getToken(), config().oauthAccessTokenTtl().toSeconds(), successor);
        } catch (RuntimeException e) {
            accessTokenService.deleteById(accessToken.getId());
            throw e;
        }
    }

    String successorOf(String refreshToken) {
        final byte[] successor = keys.hmac(SUCCESSOR_KEY_LABEL).hashString(refreshToken, StandardCharsets.UTF_8).asBytes();
        return Base64.getUrlEncoder().withoutPadding().encodeToString(successor);
    }

    private void ensureNotReplayed(OAuthRefreshToken token, Instant now) {
        if (token.usedAt() != null && token.usedAt().plus(REFRESH_TOKEN_REUSE_GRACE_PERIOD).isBefore(now)) {
            handleRefreshTokenReuse(token);
            throw OAuthException.of(INVALID_GRANT, "Invalid refresh token");
        }
    }

    private void handleRefreshTokenReuse(OAuthRefreshToken token) {
        LOG.warn("Refresh token reuse detected for OAuth client <{}> of user <{}>, revoking all of its tokens.", token.clientId(), token.username());
        revokeTokens(token.username(), token.clientId());
        auditEventSender.success(AuditActor.user(token.username()), MCP_OAUTH_REFRESH_TOKEN_REUSE, Map.of("client_id", token.clientId()));
    }

    private long revokeTokens(String username, String clientId) {
        final long refreshTokens = refreshTokenService.deleteByUsernameAndClientId(username, clientId);
        final int accessTokens = accessTokenService.deleteAllForOAuthClient(username, clientId);
        return refreshTokens + accessTokens;
    }

    private OAuthClient loadClient(@Nullable String clientId) {
        if (isBlank(clientId)) {
            throw OAuthException.invalidClient("Missing client_id");
        }
        final OAuthClient client = clientIds.decode(clientId).orElseThrow(() -> OAuthException.invalidClient("Unknown client"));
        final List<String> allowedRedirectUris = config().oauthAllowedRedirectUris();
        if (client.redirectUris().stream().noneMatch(uri -> RedirectUriPolicy.isAllowed(uri, allowedRedirectUris))) {
            throw OAuthException.invalidClient("None of the client's redirect URIs is allowed anymore");
        }
        return client;
    }

    private User loadAuthorizedUser(String userId) {
        final User user = userService.loadById(userId);
        if (user == null || user.getAccountStatus() != User.AccountStatus.ENABLED) {
            throw OAuthException.of(INVALID_GRANT, "User does not exist or is disabled");
        }
        final GranteeAuthorizer authorizer = granteeAuthorizerFactory.create(user);
        if (!authorizer.isPermitted(RestPermissions.MCP_SERVER_ACCESS)
                || !authorizer.isPermitted(RestPermissions.USERS_TOKENCREATE, user.getName())) {
            throw OAuthException.of(INVALID_GRANT, "User is not allowed to access the MCP server or create access tokens");
        }
        return user;
    }

    @Nullable
    private static String validateResource(@Nullable String requested, @Nullable String granted) {
        if (isBlank(requested)) {
            return granted;
        }
        if (!McpOAuthUrls.isMcpResource(requested) || (granted != null && !granted.equals(requested))) {
            throw OAuthException.of(INVALID_TARGET, "The requested resource does not match the authorization");
        }
        return requested;
    }

    private static String resolveRedirectUri(OAuthClient client, @Nullable String redirectUri, List<String> allowedRedirectUris) {
        final List<String> registeredUris = client.redirectUris().stream()
                .filter(uri -> RedirectUriPolicy.isAllowed(uri, allowedRedirectUris))
                .toList();
        if (isBlank(redirectUri)) {
            if (registeredUris.size() == 1 && client.redirectUris().size() == 1) {
                return registeredUris.getFirst();
            }
            throw OAuthException.of(INVALID_REQUEST, "Missing redirect_uri");
        }
        return registeredUris.stream()
                .flatMap(registered -> RedirectUriPolicy.resolve(registered, redirectUri).stream())
                .findFirst()
                .orElseThrow(() -> OAuthException.of(INVALID_REQUEST, "redirect_uri is not registered for this client or no longer allowed"));
    }

    private static String errorRedirectUri(String redirectUri, String error, @Nullable String description, @Nullable String state, String issuer) {
        final Map<String, String> params = new LinkedHashMap<>();
        params.put("error", error);
        if (description != null) {
            params.put("error_description", description);
        }
        return clientRedirect(redirectUri, params, state, issuer);
    }

    private static String clientRedirect(String redirectUri, Map<String, String> params, @Nullable String state, String issuer) {
        params.put("iss", issuer);
        if (state != null) {
            params.put("state", state);
        }
        return appendQueryParameters(redirectUri, params);
    }

    // UriBuilder would interpret braces in client-provided values as URI templates
    public static String appendQueryParameters(String uri, Map<String, String> params) {
        final String query = params.entrySet().stream()
                .map(e -> f("%s=%s", e.getKey(), URLEncoder.encode(e.getValue(), StandardCharsets.UTF_8)))
                .collect(Collectors.joining("&"));
        return f("%s%s%s", uri, uri.contains("?") ? "&" : "?", query);
    }

    private String clientName(String clientId) {
        return clientIds.decode(clientId).map(OAuthClient::clientName).orElse(DEFAULT_CLIENT_NAME);
    }

    private static String sanitizeClientName(@Nullable String clientName) {
        if (isBlank(clientName)) {
            return DEFAULT_CLIENT_NAME;
        }
        final String printable = clientName.replaceAll("\\p{Cntrl}", "").strip();
        return printable.isEmpty() ? DEFAULT_CLIENT_NAME : StringUtils.truncate(printable, MAX_CLIENT_NAME_LENGTH);
    }

    private static Map<String, Object> clientContext(OAuthClient client) {
        return Map.of("client_id", client.clientId(), "client_name", client.clientName());
    }
}
