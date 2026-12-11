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
package org.graylog2.shared.inputs;

import com.codahale.metrics.MetricRegistry;
import com.google.common.eventbus.EventBus;
import org.graylog2.Configuration;
import org.graylog2.cluster.leader.LeaderElectionService;
import org.graylog2.featureflag.FeatureFlags;
import org.graylog2.plugin.IOState;
import org.graylog2.plugin.ServerStatus;
import org.graylog2.plugin.buffers.InputBuffer;
import org.graylog2.plugin.inputs.MessageInput;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class InputLauncherTest {
    @Mock
    private IOState.Factory<MessageInput> inputStateFactory;
    @Mock
    private InputBuffer inputBuffer;
    @Mock
    private PersistedInputs persistedInputs;
    @Mock
    private Configuration configuration;
    @Mock
    private LeaderElectionService leaderElectionService;
    @Mock
    private FeatureFlags featureFlags;
    @Mock
    private ServerStatus serverStatus;
    @Mock
    private EventBus eventBus;

    private final InputRegistry inputRegistry = new InputRegistry();
    private InputLauncher inputLauncher;

    @BeforeEach
    void setUp() {
        inputLauncher = new InputLauncher(inputStateFactory, inputBuffer, persistedInputs, inputRegistry,
                new MetricRegistry(), configuration, leaderElectionService, featureFlags, serverStatus);
    }

    @Test
    void doesNotLaunchInputsWhileTheNodeIsDraining() throws Exception {
        final MessageInput input = mock(MessageInput.class);
        when(input.getId()).thenReturn("input-1");
        when(input.toIdentifier()).thenReturn("input-1");
        when(inputStateFactory.create(input)).thenAnswer(invocation -> new IOState<>(eventBus, input));
        when(serverStatus.isDraining()).thenReturn(true);

        final IOState<MessageInput> inputState = inputLauncher.launch(input);

        assertThat(inputState.getState()).isEqualTo(IOState.Type.STOPPED);
        assertThat(inputRegistry.getInputState("input-1")).isSameAs(inputState);
        verify(input, never()).launch(any(), any());
    }
}
