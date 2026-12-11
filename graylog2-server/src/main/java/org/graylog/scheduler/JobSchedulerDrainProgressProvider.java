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

import jakarta.inject.Inject;
import org.graylog.scheduler.system.SystemJobSchedulerService;
import org.graylog2.system.drain.DrainProgressProvider;
import org.graylog2.system.drain.PendingWork;

import java.util.List;

/**
 * Reports the jobs that are still running on a draining node. A draining node takes no new jobs, see
 * {@link JobSchedulerService}.
 */
public class JobSchedulerDrainProgressProvider implements DrainProgressProvider {
    private final UserJobSchedulerService userJobSchedulerService;
    private final SystemJobSchedulerService systemJobSchedulerService;

    @Inject
    public JobSchedulerDrainProgressProvider(UserJobSchedulerService userJobSchedulerService,
                                             SystemJobSchedulerService systemJobSchedulerService) {
        this.userJobSchedulerService = userJobSchedulerService;
        this.systemJobSchedulerService = systemJobSchedulerService;
    }

    @Override
    public List<PendingWork> pendingWork() {
        return List.of(
                PendingWork.jobs("Job scheduler", userJobSchedulerService.runningJobs()),
                PendingWork.jobs("System job scheduler", systemJobSchedulerService.runningJobs()));
    }
}
