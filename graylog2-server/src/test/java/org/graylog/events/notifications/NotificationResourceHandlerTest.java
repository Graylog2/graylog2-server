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
package org.graylog.events.notifications;

import org.graylog.events.notifications.types.HTTPEventNotificationConfig;
import org.graylog.events.processor.DBEventDefinitionService;
import org.graylog.scheduler.DBJobDefinitionService;
import org.graylog.scheduler.JobDefinitionDto;
import org.graylog2.plugin.database.users.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.internal.verification.VerificationModeFactory.times;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.WARN)
public class NotificationResourceHandlerTest {

    private NotificationResourceHandler notificationResourceHandler;

    @Mock
    private DBNotificationService dbNotificationService;
    @Mock
    private DBJobDefinitionService jobDefinitionService;
    @Mock
    private DBEventDefinitionService eventDefinitionService;
    @Mock
    private Map<String, EventNotification.Factory> eventNotificationFactories;
    @Mock
    private EventNotification.Factory eventNotificationFactory;
    @Mock
    private EventNotification eventNotification;

    private NotificationDto getHttpNotification() {
        return NotificationDto.builder()
                .title("Foobar")
                .id("1234")
                .description("")
                .config(HTTPEventNotificationConfig.Builder.create()
                        .url("http://localhost")
                        .build())
                .build();
    }

    @BeforeEach
    public void setUp() throws Exception {
        when(dbNotificationService.get(anyString())).thenReturn(Optional.of(getHttpNotification()));
        when(eventNotificationFactory.create()).thenReturn(eventNotification);
        when(eventNotificationFactories.get(anyString())).thenReturn(eventNotificationFactory);
        notificationResourceHandler = new NotificationResourceHandler(dbNotificationService, jobDefinitionService, eventDefinitionService, eventNotificationFactories);
    }

    @Test
    public void testExecution() throws EventNotificationException {
        notificationResourceHandler.test(getHttpNotification(), "testUser");

        ArgumentCaptor<EventNotificationContext> captor = ArgumentCaptor.forClass(EventNotificationContext.class);
        verify(eventNotification, times(1)).execute(captor.capture());

        assertThat(captor.getValue()).satisfies(ctx -> {
            assertThat(ctx.event().message()).isEqualTo("Notification test message triggered from user <testUser>");
            assertThat(ctx.notificationId()).isEqualTo(NotificationTestData.TEST_NOTIFICATION_ID);
            assertThat(ctx.notificationConfig().type()).isEqualTo(HTTPEventNotificationConfig.TYPE_NAME);
            assertThat(ctx.eventDefinition().get().title()).isEqualTo("Event Definition Test Title");
        });
    }

    @Test
    public void createRejectsDtoWithId() {
        final NotificationDto dtoWithId = getHttpNotification();
        final User user = mock(User.class);

        assertThatThrownBy(() -> notificationResourceHandler.create(dtoWithId, Optional.of(user)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> notificationResourceHandler.create(dtoWithId, Optional.empty()))
                .isInstanceOf(IllegalArgumentException.class);

        verify(dbNotificationService, never()).saveWithOwnership(any(), any());
        verify(dbNotificationService, never()).save(any());
        verify(jobDefinitionService, never()).save(any());
    }

    @Test
    public void createWithoutIdSavesNewNotification() {
        final NotificationDto newDto = getHttpNotification().toBuilder().id(null).build();
        final User user = mock(User.class);
        when(dbNotificationService.saveWithOwnership(newDto, user)).thenReturn(newDto.toBuilder().id("5678").build());
        when(jobDefinitionService.save(any(JobDefinitionDto.class))).thenAnswer(invocation -> invocation.getArgument(0));

        final NotificationDto created = notificationResourceHandler.create(newDto, Optional.of(user));

        assertThat(created.id()).isEqualTo("5678");
        verify(dbNotificationService).saveWithOwnership(eq(newDto), eq(user));
        verify(dbNotificationService, never()).get(anyString());
    }
}
