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

import org.graylog.scheduler.system.SystemJobSchedulerService;
import org.graylog2.system.drain.PendingWork;
import org.graylog2.system.jobs.LegacySystemJob;
import org.graylog2.system.jobs.LegacySystemJobManager;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class JobSchedulerDrainProgressProviderTest {
    @Test
    void reportsRunningJobsOfBothSchedulersAndLegacySystemJobs() {
        final UserJobSchedulerService userJobSchedulerService = mock(UserJobSchedulerService.class);
        final SystemJobSchedulerService systemJobSchedulerService = mock(SystemJobSchedulerService.class);
        final LegacySystemJobManager legacySystemJobManager = mock(LegacySystemJobManager.class);
        when(userJobSchedulerService.runningJobs()).thenReturn(1);
        when(systemJobSchedulerService.runningJobs()).thenReturn(2);
        when(legacySystemJobManager.getRunningJobs()).thenReturn(Map.of("job", mock(LegacySystemJob.class)));

        final var provider = new JobSchedulerDrainProgressProvider(userJobSchedulerService, systemJobSchedulerService,
                legacySystemJobManager);

        assertThat(provider.pendingWork()).containsExactly(
                PendingWork.jobs("Job scheduler", 1),
                PendingWork.jobs("System job scheduler", 2),
                PendingWork.jobs("Legacy system jobs", 1));
    }
}
