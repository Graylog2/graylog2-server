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
package org.graylog.scheduler;

import com.github.joschi.jadconfig.util.Duration;
import org.graylog.scheduler.JobSchedulerService.InterruptibleSleeper;
import org.graylog.scheduler.clock.JobSchedulerClock;
import org.graylog.scheduler.eventbus.JobSchedulerEventBus;
import org.graylog.scheduler.worker.JobWorkerPool;
import org.graylog2.plugin.ServerStatus;
import org.graylog2.system.shutdown.GracefulShutdownService;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;

import static java.util.concurrent.TimeUnit.SECONDS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

public class JobSchedulerServiceTest {
    private final JobExecutionEngine jobExecutionEngine = mock(JobExecutionEngine.class);
    private final JobWorkerPool workerPool = mock(JobWorkerPool.class);
    private final ServerStatus serverStatus = mock(ServerStatus.class);

    @Test
    public void jobThatIsBeingTakenCountsAsRunning() throws Exception {
        final JobSchedulerService service = createService();
        final CompletableFuture<Integer> runningJobsWhileTakingJob = new CompletableFuture<>();
        when(jobExecutionEngine.execute()).thenAnswer(invocation -> {
            runningJobsWhileTakingJob.complete(service.runningJobs());
            return false;
        });

        service.startAsync().awaitRunning(10, SECONDS);
        try {
            // No worker slot is used while the trigger is fetched, but the job counts as running.
            assertThat(runningJobsWhileTakingJob.get(10, SECONDS)).isEqualTo(1);
        } finally {
            service.stopAsync().awaitTerminated(10, SECONDS);
        }
        assertThat(service.runningJobs()).isZero();
    }

    @Test
    public void drainingNodeTakesNoJobs() throws Exception {
        final JobSchedulerService service = createService();
        when(serverStatus.isDraining()).thenReturn(true);

        service.startAsync().awaitRunning(10, SECONDS);
        try {
            verify(serverStatus, timeout(10_000).atLeast(3)).isDraining();
        } finally {
            service.stopAsync().awaitTerminated(10, SECONDS);
        }
        verify(jobExecutionEngine, never()).execute();
        assertThat(service.runningJobs()).isZero();
    }

    private JobSchedulerService createService() {
        return new JobSchedulerService(LoggerFactory.getLogger(JobSchedulerServiceTest.class),
                pool -> jobExecutionEngine,
                workerPool,
                () -> true,
                mock(JobSchedulerClock.class),
                mock(JobSchedulerEventBus.class),
                serverStatus,
                mock(GracefulShutdownService.class),
                1000,
                Duration.milliseconds(10)) {
        };
    }

    @Test
    public void interruptibleSleeper() throws Exception {
        final Semaphore semaphore = spy(new Semaphore(1));
        final InterruptibleSleeper sleeper = new InterruptibleSleeper(semaphore);

        doReturn(false).when(semaphore).tryAcquire(1, TimeUnit.SECONDS);
        doReturn(1).when(semaphore).drainPermits();
        assertThat(sleeper.sleep(1, TimeUnit.SECONDS)).isTrue();
        verify(semaphore, times(1)).drainPermits();
        verify(semaphore, times(1)).tryAcquire(1, TimeUnit.SECONDS);

        reset(semaphore);

        doReturn(true).when(semaphore).tryAcquire(1, TimeUnit.SECONDS);
        doReturn(1).when(semaphore).drainPermits();
        assertThat(sleeper.sleep(1, TimeUnit.SECONDS)).isFalse();
        verify(semaphore, times(1)).drainPermits();
        verify(semaphore, times(1)).tryAcquire(1, TimeUnit.SECONDS);

        reset(semaphore);

        doNothing().when(semaphore).release();
        sleeper.interrupt();
        verify(semaphore, times(1)).release();
    }
}
