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
package org.graylog2.plugin;

import com.google.common.eventbus.EventBus;
import org.graylog2.GraylogNodeConfiguration;
import org.graylog2.audit.NullAuditEventSender;
import org.graylog2.plugin.lifecycles.Lifecycle;
import org.graylog2.plugin.lifecycles.LoadBalancerStatus;
import org.graylog2.plugin.system.FilePersistedNodeIdProvider;
import org.graylog2.shared.SuppressForbidden;
import org.graylog2.system.drain.NodeDrainStartedEvent;
import org.joda.time.DateTimeZone;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Collections;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.isA;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.WARN)
public class ServerStatusTest {
    @TempDir
    public File temporaryFolder;

    @Mock
    private GraylogNodeConfiguration config;
    @Mock private EventBus eventBus;

    private ServerStatus status;
    private File tempFile;

    @BeforeEach
    public void setUp() throws Exception {
        tempFile = File.createTempFile("junit", null, temporaryFolder);

        var nodeId = new FilePersistedNodeIdProvider(tempFile.getPath()).get();

        status = new ServerStatus(config, Collections.singleton(ServerStatus.Capability.SERVER), eventBus, NullAuditEventSender::new, nodeId);
    }

    @Test
    public void testGetNodeId() throws Exception {
        assertEquals(new String(Files.readAllBytes(tempFile.toPath()), StandardCharsets.UTF_8), status.getNodeId().toString());
    }

    @Test
    public void testGetLifecycle() throws Exception {
        assertEquals(Lifecycle.UNINITIALIZED, status.getLifecycle());
    }

    @Test
    public void testSetLifecycleRunning() throws Exception {
        status.start();
        assertTrue(status.isProcessing());
        verify(eventBus).post(Lifecycle.RUNNING);
    }

    @Test
    public void testSetLifecycleUninitialized() throws Exception {
        assertFalse(status.isProcessing());
        verify(eventBus, never()).post(Lifecycle.UNINITIALIZED);
    }

    @Test
    public void testSetLifecycleStarting() throws Exception {
        status.initialize();
        assertFalse(status.isProcessing());
        verify(eventBus).post(Lifecycle.STARTING);
    }

    @Test
    public void testSetLifecyclePaused() throws Exception {
        status.pauseMessageProcessing(false);
        assertFalse(status.isProcessing());
        verify(eventBus).post(Lifecycle.PAUSED);
    }

    @Test
    public void testAwaitRunning() throws Exception {
        final Runnable runnable = mock(Runnable.class);
        final CountDownLatch startLatch = new CountDownLatch(1);
        final CountDownLatch stopLatch = new CountDownLatch(1);

        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    startLatch.countDown();
                    status.awaitRunning(runnable);
                } finally {
                    stopLatch.countDown();
                }
            }
        }).start();

        startLatch.await(5, TimeUnit.SECONDS);
        verify(runnable, never()).run();

        status.start();

        stopLatch.await(5, TimeUnit.SECONDS);
        verify(runnable).run();
    }

    @Test
    public void testAwaitRunningWithException() throws Exception {
        final Runnable runnable = mock(Runnable.class);
        final CountDownLatch startLatch = new CountDownLatch(1);
        final CountDownLatch stopLatch = new CountDownLatch(1);
        final AtomicBoolean exceptionCaught = new AtomicBoolean(false);

        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    startLatch.countDown();
                    status.awaitRunning(runnable);
                    exceptionCaught.set(true);
                } finally {
                    stopLatch.countDown();
                }
            }
        }).start();

        startLatch.await(5, TimeUnit.SECONDS);
        status.start();
        stopLatch.await(5, TimeUnit.SECONDS);

        assertTrue(exceptionCaught.get());
    }

    @Test
    public void testGetStartedAt() throws Exception {
        assertNotNull(status.getStartedAt());
    }

    @Test
    @SuppressForbidden("Deliberate invocation")
    public void testGetTimezone() throws Exception {
        assertEquals(DateTimeZone.getDefault(), status.getTimezone());
    }

    @Test
    public void testAddCapability() throws Exception {
        assertEquals(status, status.addCapability(ServerStatus.Capability.LOCALMODE));
        assertTrue(status.hasCapabilities(ServerStatus.Capability.SERVER, ServerStatus.Capability.LOCALMODE));
    }

    @Test
    public void testPauseMessageProcessing() throws Exception {
        status.pauseMessageProcessing();

        assertEquals(Lifecycle.PAUSED, status.getLifecycle());
        assertTrue(status.processingPauseLocked());
    }

    @Test
    public void testPauseMessageProcessingWithLock() throws Exception {
        status.pauseMessageProcessing(true);

        assertEquals(Lifecycle.PAUSED, status.getLifecycle());
        assertTrue(status.processingPauseLocked());
    }

    @Test
    public void testPauseMessageProcessingWithoutLock() throws Exception {
        status.pauseMessageProcessing(false);

        assertEquals(Lifecycle.PAUSED, status.getLifecycle());
        assertFalse(status.processingPauseLocked());
    }

    @Test
    public void testPauseMessageProcessingNotOverridingLock() throws Exception {
        status.pauseMessageProcessing(true);
        status.pauseMessageProcessing(false);

        assertTrue(status.processingPauseLocked());
    }

    @Test
    public void testResumeMessageProcessingWithoutLock() throws Exception {
        status.pauseMessageProcessing(false);
        status.resumeMessageProcessing();

        assertEquals(Lifecycle.RUNNING, status.getLifecycle());
    }

    @Test
    public void testResumeMessageProcessingWithLock() throws Exception {
        assertThrows(ProcessingPauseLockedException.class, () -> {
            status.pauseMessageProcessing(true);
            status.resumeMessageProcessing();
        });
    }

    @Test
    public void testUnlockProcessingPause() throws Exception {
        status.pauseMessageProcessing(true);
        assertTrue(status.processingPauseLocked());

        status.unlockProcessingPause();
        assertFalse(status.processingPauseLocked());
    }

    @Test
    public void testSetLocalMode() throws Exception {
        status.setLocalMode(false);
        assertFalse(status.hasCapability(ServerStatus.Capability.LOCALMODE));

        status.setLocalMode(true);
        assertTrue(status.hasCapability(ServerStatus.Capability.LOCALMODE));
    }

    @Test
    public void testStartDraining() {
        status.start();
        assertFalse(status.isDraining());
        assertEquals(LoadBalancerStatus.ALIVE, status.getLoadBalancerStatus());

        assertTrue(status.startDraining());

        assertTrue(status.isDraining());
        assertTrue(status.getDrainingSince().isPresent());
        assertEquals(Lifecycle.DRAINING, status.getLifecycle());
        assertEquals(LoadBalancerStatus.DEAD, status.getLoadBalancerStatus());
        assertTrue(status.isProcessing());
        verify(eventBus).post(Lifecycle.DRAINING);
        verify(eventBus).post(new NodeDrainStartedEvent(status.getDrainingSince().orElseThrow()));
    }

    @Test
    public void testStartDrainingTwiceDoesNothing() {
        status.start();
        assertTrue(status.startDraining());
        final var drainingSince = status.getDrainingSince();

        assertFalse(status.startDraining());

        assertEquals(drainingSince, status.getDrainingSince());
        verify(eventBus, times(1)).post(Lifecycle.DRAINING);
        verify(eventBus, times(1)).post(isA(NodeDrainStartedEvent.class));
    }

    @Test
    public void testStartDrainingIsRejectedWhileStartingOrHalting() {
        status.initialize();
        assertThrows(IllegalStateException.class, () -> status.startDraining());

        status.start();
        status.shutdown();
        assertThrows(IllegalStateException.class, () -> status.startDraining());
        assertFalse(status.isDraining());
    }

    @Test
    public void testDrainingNodeStaysDeadOnLifecycleChanges() {
        status.start();
        status.startDraining();

        // Journal throttling, load balancer overrides and resuming processing must not make the node ALIVE again.
        status.throttle();
        assertEquals(Lifecycle.DRAINING, status.getLifecycle());
        status.running();
        assertEquals(Lifecycle.DRAINING, status.getLifecycle());
        status.overrideLoadBalancerAlive();
        assertEquals(Lifecycle.DRAINING, status.getLifecycle());
        status.overrideLoadBalancerThrottled();
        assertEquals(Lifecycle.DRAINING, status.getLifecycle());
        assertEquals(LoadBalancerStatus.DEAD, status.getLoadBalancerStatus());
        verify(eventBus, never()).post(Lifecycle.THROTTLED);
        verify(eventBus, never()).post(Lifecycle.OVERRIDE_LB_ALIVE);

        // Shutting down still works.
        status.shutdown();
        assertEquals(Lifecycle.HALTING, status.getLifecycle());
    }

    @Test
    public void testPausingAndResumingProcessingWhileDraining() throws Exception {
        status.start();
        status.startDraining();

        status.pauseMessageProcessing(false);
        assertEquals(Lifecycle.PAUSED, status.getLifecycle());
        assertFalse(status.isProcessing());
        assertEquals(LoadBalancerStatus.DEAD, status.getLoadBalancerStatus());

        status.resumeMessageProcessing();
        assertEquals(Lifecycle.DRAINING, status.getLifecycle());
        assertTrue(status.isProcessing());
    }

    @Test
    public void testStartDrainingWhilePausedKeepsProcessingPaused() throws Exception {
        status.start();
        status.pauseMessageProcessing(false);

        assertTrue(status.startDraining());

        assertEquals(Lifecycle.PAUSED, status.getLifecycle());
        assertFalse(status.isProcessing());
        assertEquals(LoadBalancerStatus.DEAD, status.getLoadBalancerStatus());
        verify(eventBus, never()).post(Lifecycle.DRAINING);
        // Subscribers learn about the drain although the lifecycle stays PAUSED.
        verify(eventBus).post(isA(NodeDrainStartedEvent.class));

        status.resumeMessageProcessing();
        assertEquals(Lifecycle.DRAINING, status.getLifecycle());
    }
}
