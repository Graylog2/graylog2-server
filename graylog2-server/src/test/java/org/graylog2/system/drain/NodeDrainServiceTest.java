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
package org.graylog2.system.drain;

import com.google.common.eventbus.EventBus;
import org.graylog2.plugin.IOState;
import org.graylog2.plugin.ServerStatus;
import org.graylog2.plugin.inputs.MessageInput;
import org.graylog2.plugin.lifecycles.Lifecycle;
import org.graylog2.plugin.lifecycles.LoadBalancerStatus;
import org.graylog2.shared.inputs.InputLauncher;
import org.graylog2.shared.inputs.InputRegistry;
import org.graylog2.shared.system.activities.ActivityWriter;
import org.joda.time.DateTime;
import org.joda.time.DateTimeZone;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class NodeDrainServiceTest {
    private static final int LB_RECOGNITION_PERIOD_SECONDS = 3;

    @Mock
    private ServerStatus serverStatus;
    @Mock
    private InputLauncher inputLauncher;
    @Mock
    private ActivityWriter activityWriter;
    @Mock
    private ScheduledExecutorService executor;
    @Mock
    private EventBus eventBus;
    @Mock
    private DrainableInput drainableInput;

    private final InputRegistry inputRegistry = new InputRegistry();
    private final AtomicLong journalEntries = new AtomicLong();
    private NodeDrainService service;

    @BeforeEach
    void setUp() {
        final DrainProgressProvider journalProvider = () -> List.of(PendingWork.journal("Message journal", journalEntries.get()));
        service = new NodeDrainService(serverStatus, inputRegistry, inputLauncher, Set.of(drainableInput),
                Set.of(journalProvider), activityWriter, LB_RECOGNITION_PERIOD_SECONDS, executor);

        when(serverStatus.getLifecycle()).thenReturn(Lifecycle.RUNNING);
        when(serverStatus.getLoadBalancerStatus()).thenReturn(LoadBalancerStatus.ALIVE);
        when(serverStatus.getDrainingSince()).thenReturn(Optional.empty());
        when(serverStatus.isProcessing()).thenReturn(true);
    }

    @Test
    void startDrainingStopsInputsAfterTheLoadBalancerRecognitionPeriod() {
        when(serverStatus.startDraining()).thenReturn(true);

        assertThat(service.startDraining()).isTrue();

        final ArgumentCaptor<Runnable> stopInputs = ArgumentCaptor.forClass(Runnable.class);
        verify(executor).schedule(stopInputs.capture(), eq((long) LB_RECOGNITION_PERIOD_SECONDS), eq(TimeUnit.SECONDS));
        verify(activityWriter).write(any());

        final IOState<MessageInput> running = registerInput("running", IOState.Type.RUNNING);
        stopInputs.getValue().run();

        assertThat(running.getState()).isEqualTo(IOState.Type.STOPPED);
        verify(running.getStoppable()).stop();
    }

    @Test
    void startDrainingStopsInputsEvenIfTheActivityCannotBeWritten() {
        when(serverStatus.startDraining()).thenReturn(true);
        doThrow(new IllegalStateException("MongoDB is unavailable")).when(activityWriter).write(any());

        // Drain mode cannot be started again, so a failing activity entry must neither fail the call nor keep the
        // inputs running.
        assertThat(service.startDraining()).isTrue();

        verify(executor).schedule(any(Runnable.class), eq((long) LB_RECOGNITION_PERIOD_SECONDS), eq(TimeUnit.SECONDS));
    }

    @Test
    void stopInputsStopsInputsOutsideTheInputRegistry() {
        service.stopInputs();

        verify(drainableInput).stopForDrain();
    }

    @Test
    void drainingNodeIsNotDrainedWhileAnInputOutsideTheInputRegistryAcceptsMessages() {
        when(serverStatus.isDraining()).thenReturn(true);
        when(drainableInput.acceptsMessages()).thenReturn(true);
        service.stopInputs();

        assertThat(service.status().runningInputs()).isEqualTo(1);
        assertThat(service.status().drained()).isFalse();

        when(drainableInput.acceptsMessages()).thenReturn(false);
        assertThat(service.status().runningInputs()).isZero();
        assertThat(service.status().drained()).isTrue();
    }

    @Test
    void startDrainingOnADrainingNodeDoesNothing() {
        when(serverStatus.startDraining()).thenReturn(false);

        assertThat(service.startDraining()).isFalse();

        verifyNoInteractions(executor, activityWriter);
    }

    @Test
    void startDrainingFailsIfTheNodeCannotBeDrained() {
        when(serverStatus.startDraining()).thenThrow(new IllegalStateException("starting"));

        assertThatThrownBy(() -> service.startDraining()).isInstanceOf(IllegalStateException.class);

        verifyNoInteractions(executor);
    }

    @Test
    void stopInputsStopsRunningAndFailedInputsOnly() {
        final IOState<MessageInput> running = registerInput("running", IOState.Type.RUNNING);
        final IOState<MessageInput> failing = registerInput("failing", IOState.Type.FAILING);
        final IOState<MessageInput> failed = registerInput("failed", IOState.Type.FAILED);
        final IOState<MessageInput> setup = registerInput("setup", IOState.Type.SETUP);

        service.stopInputs();

        assertThat(running.getState()).isEqualTo(IOState.Type.STOPPED);
        assertThat(failing.getState()).isEqualTo(IOState.Type.STOPPED);
        assertThat(failed.getState()).isEqualTo(IOState.Type.STOPPED);
        assertThat(setup.getState()).isEqualTo(IOState.Type.SETUP);
        verify(setup.getStoppable(), never()).stop();
    }

    @Test
    void stopInputsContinuesIfAnInputFailsToStop() {
        final IOState<MessageInput> broken = registerInput("broken", IOState.Type.RUNNING);
        doThrow(new IllegalStateException("boom")).when(broken.getStoppable()).stop();
        final IOState<MessageInput> running = registerInput("running", IOState.Type.RUNNING);

        service.stopInputs();

        assertThat(running.getState()).isEqualTo(IOState.Type.STOPPED);
        assertThat(service.status().inputsStopped()).isTrue();
    }

    @Test
    void nodeThatIsNotDrainingIsNotDrained() {
        final DrainStatus status = service.status();

        assertThat(status.draining()).isFalse();
        assertThat(status.drained()).isFalse();
        assertThat(status.drainingSince()).isNull();
        assertThat(status.pendingWork()).containsExactly(PendingWork.journal("Message journal", 0));
    }

    @Test
    void drainingNodeIsDrainedOnceInputsAreStoppedAndNoWorkIsPending() {
        final DateTime drainingSince = new DateTime(2026, 11, 20, 10, 0, DateTimeZone.UTC);
        when(serverStatus.isDraining()).thenReturn(true);
        when(serverStatus.getDrainingSince()).thenReturn(Optional.of(drainingSince));
        when(serverStatus.getLifecycle()).thenReturn(Lifecycle.DRAINING);
        when(serverStatus.getLoadBalancerStatus()).thenReturn(LoadBalancerStatus.DEAD);
        registerInput("running", IOState.Type.RUNNING);
        journalEntries.set(42);

        // Inputs are still running, and the journal holds messages.
        DrainStatus status = service.status();
        assertThat(status.draining()).isTrue();
        assertThat(status.drainingSince()).isEqualTo(drainingSince);
        assertThat(status.lifecycle()).isEqualTo(Lifecycle.DRAINING);
        assertThat(status.loadBalancerStatus()).isEqualTo(LoadBalancerStatus.DEAD);
        assertThat(status.runningInputs()).isEqualTo(1);
        assertThat(status.inputsStopped()).isFalse();
        assertThat(status.drained()).isFalse();

        // Inputs are stopped, but the journal still holds messages.
        service.stopInputs();
        status = service.status();
        assertThat(status.runningInputs()).isZero();
        assertThat(status.inputsStopped()).isTrue();
        assertThat(status.pendingWork()).containsExactly(PendingWork.journal("Message journal", 42));
        assertThat(status.drained()).isFalse();

        // The journal has been processed.
        journalEntries.set(0);
        assertThat(service.status().drained()).isTrue();
    }

    @Test
    void drainingNodeIsNotDrainedWhileAnInputIsStopping() {
        // Another stop, e.g. by a user, is still closing the input when the drain stops the inputs.
        when(serverStatus.isDraining()).thenReturn(true);
        final IOState<MessageInput> stopping = registerInput("stopping", IOState.Type.STOPPING);
        service.stopInputs();

        DrainStatus status = service.status();
        assertThat(status.inputsStopped()).isTrue();
        assertThat(status.runningInputs()).isEqualTo(1);
        assertThat(status.drained()).isFalse();

        stopping.setState(IOState.Type.STOPPED);
        status = service.status();
        assertThat(status.runningInputs()).isZero();
        assertThat(status.drained()).isTrue();
    }

    @Test
    void drainingNodeIsNotDrainedWhileAnInputIsBeingLaunched() {
        // A queued launch, and a launch that has started the input but not yet stopped it again.
        when(serverStatus.isDraining()).thenReturn(true);
        registerInput("queued", IOState.Type.CREATED);
        registerInput("launched", IOState.Type.RUNNING);
        when(inputLauncher.launchingInputIds()).thenReturn(Set.of("queued", "launched"));
        service.stopInputs();

        DrainStatus status = service.status();
        assertThat(status.runningInputs()).isEqualTo(2);
        assertThat(status.drained()).isFalse();

        when(inputLauncher.launchingInputIds()).thenReturn(Set.of());
        status = service.status();
        assertThat(status.runningInputs()).isZero();
        assertThat(status.drained()).isTrue();
    }

    @Test
    void drainingNodeWithoutInputsIsNotDrainedBeforeTheInputsWereStopped() {
        // Gives load balancers the recognition period, even if there is nothing to stop.
        when(serverStatus.isDraining()).thenReturn(true);

        assertThat(service.status().drained()).isFalse();

        service.stopInputs();
        assertThat(service.status().drained()).isTrue();
    }

    private IOState<MessageInput> registerInput(String id, IOState.Type state) {
        final MessageInput input = mock(MessageInput.class);
        when(input.getId()).thenReturn(id);
        when(input.toIdentifier()).thenReturn(id);
        final IOState<MessageInput> inputState = new IOState<>(eventBus, input, state);
        inputRegistry.add(inputState);
        return inputState;
    }
}
