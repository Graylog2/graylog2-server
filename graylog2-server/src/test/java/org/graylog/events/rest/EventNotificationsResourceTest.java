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
package org.graylog.events.rest;

import jakarta.ws.rs.BadRequestException;
import jakarta.ws.rs.core.Response;
import org.graylog.events.notifications.DBNotificationService;
import org.graylog.events.notifications.NotificationDto;
import org.graylog.events.notifications.NotificationResourceHandler;
import org.graylog.events.notifications.types.HTTPEventNotificationConfig;
import org.graylog.plugins.views.startpage.recentActivities.RecentActivityService;
import org.graylog.security.UserContext;
import org.graylog.security.shares.CreateEntityRequest;
import org.graylog.security.shares.EntitySharesService;
import org.graylog2.configuration.EmailConfiguration;
import org.graylog2.plugin.database.users.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EventNotificationsResourceTest {
    @Mock
    private DBNotificationService dbNotificationService;
    @Mock
    private NotificationResourceHandler resourceHandler;
    @Mock
    private RecentActivityService recentActivityService;
    @Mock
    private EntitySharesService entitySharesService;

    private EventNotificationsResource resource;

    @BeforeEach
    void setUp() {
        resource = new EventNotificationsResource(dbNotificationService, Set.of(), resourceHandler,
                new EmailConfiguration(), recentActivityService, entitySharesService);
    }

    @Test
    void createWithIdIsRejected() {
        final NotificationDto dto = httpNotification().toBuilder().id("54e3deadbeefdeadbeefaffe").build();
        final CreateEntityRequest<NotificationDto> request = CreateEntityRequest.create(dto, null);
        final UserContext userContext = mock(UserContext.class);

        assertThatThrownBy(() -> resource.create(request, userContext))
                .isInstanceOf(BadRequestException.class);

        verify(resourceHandler, never()).create(any(), any());
    }

    @Test
    void createWithoutIdSucceeds() {
        final NotificationDto dto = httpNotification();
        final User user = mock(User.class);
        final UserContext userContext = mock(UserContext.class);
        when(userContext.getUser()).thenReturn(user);
        when(resourceHandler.create(dto, Optional.of(user))).thenReturn(dto.toBuilder().id("54e3deadbeefdeadbeefaffe").build());

        final Response response = resource.create(CreateEntityRequest.create(dto, null), userContext);

        assertThat(response.getStatus()).isEqualTo(Response.Status.OK.getStatusCode());
        verify(resourceHandler).create(dto, Optional.of(user));
    }

    private static NotificationDto httpNotification() {
        return NotificationDto.builder()
                .title("Test")
                .description("")
                .config(HTTPEventNotificationConfig.Builder.create()
                        .url("http://localhost")
                        .build())
                .build();
    }
}
