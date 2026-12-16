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
import org.graylog.scheduler.eventbus.JobSchedulerEventBus;
import org.graylog.scheduler.worker.JobWorkerPool;
import org.graylog2.cluster.lock.RefreshingLockService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class JobExecutionEngineTest {

    @Mock
    private DBJobTriggerService jobTriggerService;
    @Mock
    private JobDefinitionLookup jobDefinitionLookup;
    @Mock
    private JobSchedulerEventBus eventBus;
    @Mock
    private JobScheduleStrategies scheduleStrategies;
    @Mock
    private JobTriggerUpdates.Factory jobTriggerUpdatesFactory;
    @Mock
    private RefreshingLockService.Factory refreshingLockServiceFactory;
    @Mock
    private Map<String, Job.Factory<? extends Job>> jobFactory;
    @Mock
    private JobSchedulerConfig jobSchedulerConfig;
    @Mock
    private JobWorkerPool workerPool;
    @Spy
    private MetricRegistry metricRegistry = new MetricRegistry();

    @Test
    void updateLockedJobsOnlyIfSomeJobWorkersRun() {
        JobExecutionEngine underTest = new JobExecutionEngine(jobTriggerService, jobDefinitionLookup, eventBus, scheduleStrategies, jobTriggerUpdatesFactory,
                refreshingLockServiceFactory, jobFactory, workerPool, "test", jobSchedulerConfig, metricRegistry);

        underTest.updateLockedJobs();
        given(workerPool.anySlotsUsed()).willReturn(true);
        underTest.updateLockedJobs();

        verify(jobTriggerService, times(1)).updateLockedJobTriggers();
    }

    @Test
    @SuppressWarnings("unchecked")
    void overdueGaugesReportDatabaseCountsAndZeroForJobTypesWithoutOverdueTriggers() {
        final Map<String, Job.Factory<? extends Job>> jobFactories = Map.of(
                "notification", mock(Job.Factory.class),
                "event-processor", mock(Job.Factory.class),
                "report", mock(Job.Factory.class));
        // The database only returns counts for job types that have overdue triggers, possibly also unknown ones.
        given(jobTriggerService.numberOfOverdueTriggers()).willReturn(Map.of("event-processor", 5L, "unknown", 2L));

        new JobExecutionEngine(jobTriggerService, jobDefinitionLookup, eventBus, scheduleStrategies, jobTriggerUpdatesFactory,
                refreshingLockServiceFactory, jobFactories, workerPool, "test", jobSchedulerConfig, metricRegistry);

        assertThat(overdueGauge("notification")).isEqualTo(0L);
        assertThat(overdueGauge("event-processor")).isEqualTo(5L);
        assertThat(overdueGauge("report")).isEqualTo(0L);
        assertThat(metricRegistry.getGauges().size()).isEqualTo(3); //unknown is not present
        // All gauges are served from one cached database query.
        verify(jobTriggerService, times(1)).numberOfOverdueTriggers();
    }

    private static String overdueGaugeName(final String jobType) {
        return MetricRegistry.name(JobExecutionEngine.class, "test", "executions", "overdue", "type", jobType);
    }

    private Object overdueGauge(final String jobType) {
        return metricRegistry.getGauges().get(overdueGaugeName(jobType)).getValue();
    }
}
