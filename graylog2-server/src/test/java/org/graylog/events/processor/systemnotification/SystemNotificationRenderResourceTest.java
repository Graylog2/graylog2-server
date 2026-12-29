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
package org.graylog.events.processor.systemnotification;

import jakarta.ws.rs.ForbiddenException;
import org.graylog.events.processor.systemnotification.SystemNotificationRenderService.Format;
import org.graylog2.notifications.Notification;
import org.graylog2.rest.URIHelper;
import org.graylog2.security.WithAuthorization;
import org.graylog2.security.WithAuthorizationExtension;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.net.URI;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@ExtendWith(WithAuthorizationExtension.class)
class SystemNotificationRenderResourceTest {
    private static final Notification.Type TYPE = Notification.Type.INPUT_FAILED_TO_START;
    private static final String KEY = "key";
    private static final TemplateRenderRequest REQUEST = TemplateRenderRequest.create(Map.of());

    private final URIHelper uriHelper = new URIHelper(URI.create("http://localhost:9000/"));

    @Mock
    private SystemNotificationRenderService renderService;

    private SystemNotificationRenderResource resource;

    @BeforeEach
    void setUp() {
        resource = new SystemNotificationRenderResource(renderService);
    }

    @Test
    @WithAuthorization(permissions = {})
    void requiresReadPermission() {
        assertAllForbidden();
    }

    @Test
    @WithAuthorization(permissions = "notifications:read:NO_INPUT_RUNNING")
    void requiresReadPermissionForTheRequestedType() {
        assertAllForbidden();
    }

    @Test
    @WithAuthorization(permissions = "notifications:read:INPUT_FAILED_TO_START")
    void rendersWithReadPermissionForTheRequestedType() {
        assertAllRendered();
    }

    @Test
    @WithAuthorization(permissions = "notifications:read")
    void rendersWithReadPermissionForAllTypes() {
        assertAllRendered();
    }

    private void assertAllForbidden() {
        assertThatThrownBy(() -> resource.renderHtml(uriHelper, TYPE, REQUEST))
                .isInstanceOf(ForbiddenException.class)
                .hasMessageContaining(TYPE.toString());
        assertThatThrownBy(() -> resource.renderHtmlWithKey(uriHelper, TYPE, KEY, REQUEST))
                .isInstanceOf(ForbiddenException.class)
                .hasMessageContaining(TYPE.toString());
        assertThatThrownBy(() -> resource.renderPlainText(uriHelper, TYPE, REQUEST))
                .isInstanceOf(ForbiddenException.class)
                .hasMessageContaining(TYPE.toString());
        assertThatThrownBy(() -> resource.renderPlainTextWithKey(uriHelper, TYPE, KEY, REQUEST))
                .isInstanceOf(ForbiddenException.class)
                .hasMessageContaining(TYPE.toString());

        verifyNoInteractions(renderService);
    }

    private void assertAllRendered() {
        mockRendering(null, Format.HTML, "html");
        mockRendering(KEY, Format.HTML, "html with key");
        mockRendering(null, Format.PLAINTEXT, "plaintext");
        mockRendering(KEY, Format.PLAINTEXT, "plaintext with key");

        assertThat(resource.renderHtml(uriHelper, TYPE, REQUEST).title()).isEqualTo("html");
        assertThat(resource.renderHtmlWithKey(uriHelper, TYPE, KEY, REQUEST).title()).isEqualTo("html with key");
        assertThat(resource.renderPlainText(uriHelper, TYPE, REQUEST).title()).isEqualTo("plaintext");
        assertThat(resource.renderPlainTextWithKey(uriHelper, TYPE, KEY, REQUEST).title()).isEqualTo("plaintext with key");
    }

    private void mockRendering(String key, Format format, String title) {
        final var response = renderService.new RenderResponse(title, "description");
        when(renderService.render(eq(TYPE), eq(key), eq(format), any(), eq(uriHelper))).thenReturn(response);
    }
}
