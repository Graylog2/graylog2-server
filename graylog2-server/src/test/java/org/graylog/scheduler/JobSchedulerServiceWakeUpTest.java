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

import com.codahale.metrics.MetricRegistry;
import com.github.joschi.jadconfig.util.Duration;
import com.google.common.util.concurrent.Uninterruptibles;
import com.google.inject.AbstractModule;
import com.google.inject.Guice;
import com.google.inject.TypeLiteral;
import com.google.inject.assistedinject.FactoryModuleBuilder;
import com.google.inject.name.Names;
import org.graylog.scheduler.clock.JobSchedulerClock;
import org.graylog.scheduler.clock.JobSchedulerSystemClock;
import org.graylog.scheduler.eventbus.JobSchedulerEventBus;
import org.graylog.scheduler.schedule.OnceJobSchedule;
import org.graylog.scheduler.worker.JobWorkerPool;
import org.graylog2.cluster.lock.RefreshingLockService;
import org.graylog2.plugin.ServerStatus;
import org.graylog2.system.shutdown.GracefulShutdownService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Verifies that a finished job wakes the scheduler loop early. The service is built through Guice with the
 * same assisted-inject factories as {@link JobSchedulerModule}, so the test fails if the execution engine
 * posts {@code JobCompletedEvent} to a different event bus than the one the service listens on.
 */
@Timeout(30)
class JobSchedulerServiceWakeUpTest {
    private static final String JOB_TYPE = "wake-up-test-job";

    private final DBJobTriggerService jobTriggerService = mock(DBJobTriggerService.class);
    private final DBJobDefinitionService jobDefinitionService = mock(DBJobDefinitionService.class);

    private final JobDefinitionDto jobDefinition = JobDefinitionDto.builder()
            .id("job-definition-1")
            .title("wake-up test")
            .description("")
            .config(new TestJobConfig())
            .build();
    private final JobTriggerDto firstTrigger = trigger("trigger-1");
    private final JobTriggerDto secondTrigger = trigger("trigger-2");

    private final CountDownLatch firstJobRunning = new CountDownLatch(1);
    private final CountDownLatch releaseFirstJob = new CountDownLatch(1);
    private final CountDownLatch loopIdle = new CountDownLatch(1);
    private final CountDownLatch secondJobDone = new CountDownLatch(1);
    private final AtomicBoolean firstJobDone = new AtomicBoolean(false);
    private final AtomicReference<Thread> loopThread = new AtomicReference<>();

    private UserJobSchedulerService service;

    @BeforeEach
    void setUp() throws Exception {
        when(jobDefinitionService.get(anyString())).thenReturn(Optional.of(jobDefinition));

        final AtomicBoolean firstHandedOut = new AtomicBoolean(false);
        final AtomicBoolean secondHandedOut = new AtomicBoolean(false);
        when(jobTriggerService.nextRunnableTrigger()).thenAnswer(invocation -> {
            if (!firstHandedOut.getAndSet(true)) {
                return Optional.of(firstTrigger);
            }
            if (firstJobDone.get() && !secondHandedOut.getAndSet(true)) {
                return Optional.of(secondTrigger);
            }
            if (!firstJobDone.get()) {
                // The first job is still running and there is nothing else to do: the loop goes to sleep next.
                loopThread.set(Thread.currentThread());
                loopIdle.countDown();
            }
            return Optional.empty();
        });

        final Job job = ctx -> {
            if (ctx.trigger().id().equals(firstTrigger.id())) {
                firstJobRunning.countDown();
                Uninterruptibles.awaitUninterruptibly(releaseFirstJob);
                firstJobDone.set(true);
            } else {
                secondJobDone.countDown();
            }
            return JobTriggerUpdate.withoutNextTime();
        };

        final ServerStatus serverStatus = mock(ServerStatus.class);
        final JobSchedulerConfig schedulerConfig = mock(JobSchedulerConfig.class);
        when(schedulerConfig.canExecute()).thenReturn(true);
        // Two workers so the loop polls for triggers (and then sleeps) while the first job is still running.
        when(schedulerConfig.numberOfWorkerThreads()).thenReturn(2);
        when(schedulerConfig.concurrencyLimits()).thenReturn(Map.of());

        service = Guice.createInjector(new AbstractModule() {
            @Override
            protected void configure() {
                install(new FactoryModuleBuilder().build(JobSchedulerEventBus.Factory.class));
                install(new FactoryModuleBuilder().build(JobExecutionEngine.Factory.class));
                install(new FactoryModuleBuilder().build(JobWorkerPool.Factory.class));
                install(new FactoryModuleBuilder().build(JobTriggerUpdates.Factory.class));

                bind(JobSchedulerClock.class).toInstance(JobSchedulerSystemClock.INSTANCE);
                bind(MetricRegistry.class).toInstance(new MetricRegistry());
                bind(JobSchedulerConfig.class).toInstance(schedulerConfig);
                bind(ServerStatus.class).toInstance(serverStatus);
                bind(GracefulShutdownService.class).toInstance(new GracefulShutdownService());
                bind(RefreshingLockService.Factory.class).toInstance(mock(RefreshingLockService.Factory.class));
                bind(DBJobTriggerService.class).toInstance(jobTriggerService);
                bind(DBJobDefinitionService.class).toInstance(jobDefinitionService);
                bind(new TypeLiteral<Map<String, Job.Factory<? extends Job>>>() {})
                        .toInstance(Map.of(JOB_TYPE, jobDefinitionDto -> job));
                bindConstant().annotatedWith(Names.named("shutdown_timeout")).to(5_000);
                // Far longer than the test timeout: the second job can only run if the loop is woken early.
                bind(Duration.class).annotatedWith(Names.named(JobSchedulerConfiguration.LOOP_SLEEP_DURATION))
                        .toInstance(Duration.hours(1));
            }
        }).getInstance(UserJobSchedulerService.class);
    }

    @AfterEach
    void tearDown() throws Exception {
        releaseFirstJob.countDown();
        if (service != null && service.isRunning()) {
            service.stopAsync().awaitTerminated(10, TimeUnit.SECONDS);
        }
    }

    @Test
    void finishedJobWakesSchedulerLoop() throws Exception {
        service.startAsync().awaitRunning();

        assertThat(firstJobRunning.await(10, TimeUnit.SECONDS)).as("first job started").isTrue();
        assertThat(loopIdle.await(10, TimeUnit.SECONDS)).as("loop found no more triggers").isTrue();
        awaitTimedWaiting(loopThread.get());

        // The loop now sleeps for the full loop duration unless the finished job wakes it up.
        releaseFirstJob.countDown();

        assertThat(secondJobDone.await(10, TimeUnit.SECONDS))
                .as("second job ran before the loop sleep duration elapsed")
                .isTrue();
    }

    private static void awaitTimedWaiting(Thread thread) throws InterruptedException {
        final long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
        while (thread.getState() != Thread.State.TIMED_WAITING) {
            assertThat(System.nanoTime()).as("scheduler loop went to sleep").isLessThan(deadline);
            Thread.sleep(10);
        }
    }

    private JobTriggerDto trigger(String id) {
        return JobTriggerDto.builder()
                .id(id)
                .jobDefinitionType(JOB_TYPE)
                .jobDefinitionId(jobDefinition.id())
                .schedule(OnceJobSchedule.create())
                .build();
    }

    private static class TestJobConfig implements JobDefinitionConfig {
        @Override
        public String type() {
            return JOB_TYPE;
        }
    }
}
