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

import java.util.concurrent.CountDownLatch;

import static java.util.concurrent.TimeUnit.SECONDS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.lenient;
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
        final MessageInput input = mockInput("input-1");
        when(serverStatus.isDraining()).thenReturn(true);

        final IOState<MessageInput> inputState = inputLauncher.launch(input);

        assertThat(inputState.getState()).isEqualTo(IOState.Type.STOPPED);
        assertThat(inputRegistry.getInputState("input-1")).isSameAs(inputState);
        assertThat(inputLauncher.launchingInputIds()).isEmpty();
        verify(input, never()).launch(any(), any());
    }

    @Test
    void doesNotLaunchAQueuedInputOnceTheNodeIsDraining() throws Exception {
        final MessageInput input = mockInput("input-1");
        // Not draining yet when the launch is queued, but when it runs.
        when(serverStatus.isDraining()).thenReturn(false, true);

        final IOState<MessageInput> inputState = inputLauncher.launch(input);

        await().atMost(10, SECONDS).until(() -> inputLauncher.launchingInputIds().isEmpty());
        assertThat(inputState.getState()).isEqualTo(IOState.Type.STOPPED);
        verify(input, never()).launch(any(), any());
    }

    @Test
    void stopsAnInputThatWasLaunchedWhileTheNodeStartedDraining() throws Exception {
        final MessageInput input = mockInput("input-1");
        // The node starts draining while the input is launching.
        when(serverStatus.isDraining()).thenReturn(false, false, true);

        final IOState<MessageInput> inputState = inputLauncher.launch(input);

        await().atMost(10, SECONDS).until(() -> inputLauncher.launchingInputIds().isEmpty());
        assertThat(inputState.getState()).isEqualTo(IOState.Type.STOPPED);
        verify(input).launch(any(), any());
        verify(input).stop();
    }

    @Test
    void countsAnInputAsLaunchingUntilItsLaunchHasFinished() throws Exception {
        final MessageInput input = mockInput("input-1");
        final CountDownLatch launching = new CountDownLatch(1);
        final CountDownLatch finishLaunch = new CountDownLatch(1);
        doAnswer(invocation -> {
            launching.countDown();
            finishLaunch.await();
            return null;
        }).when(input).launch(any(), any());

        final IOState<MessageInput> inputState = inputLauncher.launch(input);

        assertThat(launching.await(10, SECONDS)).isTrue();
        assertThat(inputLauncher.launchingInputIds()).containsExactly("input-1");
        assertThat(inputState.getState()).isEqualTo(IOState.Type.STARTING);

        finishLaunch.countDown();
        await().atMost(10, SECONDS).until(() -> inputLauncher.launchingInputIds().isEmpty());
        assertThat(inputState.getState()).isEqualTo(IOState.Type.RUNNING);
    }

    private MessageInput mockInput(String id) {
        final MessageInput input = mock(MessageInput.class);
        when(input.getId()).thenReturn(id);
        lenient().when(input.toIdentifier()).thenReturn(id);
        when(inputStateFactory.create(input)).thenAnswer(invocation -> new IOState<>(eventBus, input));
        return input;
    }
}
