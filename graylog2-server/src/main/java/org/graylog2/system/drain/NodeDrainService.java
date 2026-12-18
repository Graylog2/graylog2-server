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

import com.google.common.annotations.VisibleForTesting;
import com.google.common.collect.Sets;
import com.google.common.util.concurrent.ThreadFactoryBuilder;
import jakarta.inject.Inject;
import jakarta.inject.Named;
import jakarta.inject.Singleton;
import org.graylog2.plugin.IOState;
import org.graylog2.plugin.ServerStatus;
import org.graylog2.plugin.Tools;
import org.graylog2.plugin.inputs.MessageInput;
import org.graylog2.shared.inputs.InputLauncher;
import org.graylog2.shared.inputs.InputRegistry;
import org.graylog2.shared.system.activities.Activity;
import org.graylog2.shared.system.activities.ActivityWriter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Drains a Graylog server node before it gets removed from the cluster, so that it can be shut down without losing
 * messages.
 * <p>
 * Draining a node:
 * <ol>
 *     <li>makes it report itself DEAD to load balancers and stops it from taking new job scheduler jobs, see
 *     {@link ServerStatus#startDraining()},</li>
 *     <li>stops its inputs after the load balancer recognition period, and keeps them from being started again,</li>
 *     <li>keeps processing the messages in its journals.</li>
 * </ol>
 * The node is drained when its inputs are stopped and no {@link DrainProgressProvider} reports pending work.
 * Drain mode lasts until the node is shut down.
 */
@Singleton
public class NodeDrainService {
    private static final Logger LOG = LoggerFactory.getLogger(NodeDrainService.class);

    /** Inputs in these states are stopped when the node drains. FAILED inputs are stopped to clear their failure. */
    private static final Set<IOState.Type> STOPPED_WHEN_DRAINING = Sets.immutableEnumSet(
            IOState.Type.CREATED,
            IOState.Type.STARTING,
            IOState.Type.RUNNING,
            IOState.Type.FAILING,
            IOState.Type.FAILED);
    /** Inputs in these states may still accept messages. */
    private static final Set<IOState.Type> RUNNING_STATES = Sets.immutableEnumSet(
            IOState.Type.STARTING,
            IOState.Type.RUNNING,
            IOState.Type.FAILING,
            IOState.Type.STOPPING);

    private final ServerStatus serverStatus;
    private final InputRegistry inputRegistry;
    private final InputLauncher inputLauncher;
    private final Set<DrainableInput> drainableInputs;
    private final Set<DrainProgressProvider> progressProviders;
    private final ActivityWriter activityWriter;
    private final int loadBalancerRecognitionPeriodSeconds;
    private final ScheduledExecutorService executor;

    private volatile boolean inputsStopped = false;

    @Inject
    public NodeDrainService(ServerStatus serverStatus,
                            InputRegistry inputRegistry,
                            InputLauncher inputLauncher,
                            Set<DrainableInput> drainableInputs,
                            Set<DrainProgressProvider> progressProviders,
                            ActivityWriter activityWriter,
                            @Named("lb_recognition_period_seconds") int loadBalancerRecognitionPeriodSeconds) {
        this(serverStatus, inputRegistry, inputLauncher, drainableInputs, progressProviders, activityWriter,
                loadBalancerRecognitionPeriodSeconds,
                Executors.newSingleThreadScheduledExecutor(new ThreadFactoryBuilder()
                        .setNameFormat("node-drain-%d")
                        .setDaemon(true)
                        .setUncaughtExceptionHandler(new Tools.LogUncaughtExceptionHandler(LOG))
                        .build()));
    }

    @VisibleForTesting
    NodeDrainService(ServerStatus serverStatus,
                     InputRegistry inputRegistry,
                     InputLauncher inputLauncher,
                     Set<DrainableInput> drainableInputs,
                     Set<DrainProgressProvider> progressProviders,
                     ActivityWriter activityWriter,
                     int loadBalancerRecognitionPeriodSeconds,
                     ScheduledExecutorService executor) {
        this.serverStatus = serverStatus;
        this.inputRegistry = inputRegistry;
        this.inputLauncher = inputLauncher;
        this.drainableInputs = drainableInputs;
        this.progressProviders = progressProviders;
        this.activityWriter = activityWriter;
        this.loadBalancerRecognitionPeriodSeconds = loadBalancerRecognitionPeriodSeconds;
        this.executor = executor;
    }

    /**
     * Puts this node into drain mode. Calling it on a draining node does nothing.
     *
     * @return true if this call started drain mode, false if the node was already draining
     * @throws IllegalStateException if the node cannot be drained, because it is still starting or shutting down
     */
    public boolean startDraining() {
        if (!serverStatus.startDraining()) {
            return false;
        }

        LOG.info("Node is draining. Its load balancer status is now DEAD. Waiting <{}sec> for possible load balancers " +
                "to recognize the change before stopping all inputs.", loadBalancerRecognitionPeriodSeconds);
        // Like a graceful shutdown, give load balancers time to stop sending messages before closing the inputs.
        // Schedule this first: drain mode cannot be started again, so nothing may keep the inputs from being stopped.
        executor.schedule(this::stopInputs, loadBalancerRecognitionPeriodSeconds, TimeUnit.SECONDS);

        try {
            activityWriter.write(new Activity("Drain mode started. Inputs will be stopped, journals will be processed.",
                    NodeDrainService.class));
        } catch (Exception e) {
            LOG.warn("Could not write the activity entry for the start of drain mode.", e);
        }
        return true;
    }

    public DrainStatus status() {
        final boolean draining = serverStatus.isDraining();
        final int runningInputs = countRunningInputs();
        final List<PendingWork> pendingWork = progressProviders.stream()
                .map(DrainProgressProvider::pendingWork)
                .flatMap(Collection::stream)
                .toList();
        final boolean drained = draining
                && inputsStopped
                && runningInputs == 0
                && pendingWork.stream().allMatch(work -> work.pending() <= 0);

        return new DrainStatus(
                draining,
                serverStatus.getDrainingSince().orElse(null),
                drained,
                serverStatus.getLifecycle(),
                serverStatus.getLoadBalancerStatus(),
                serverStatus.isProcessing(),
                inputsStopped,
                runningInputs,
                pendingWork);
    }

    @VisibleForTesting
    void stopInputs() {
        LOG.info("Stopping all inputs, because the node is draining.");
        for (final IOState<MessageInput> inputState : inputRegistry.getInputStates()) {
            if (!STOPPED_WHEN_DRAINING.contains(inputState.getState())) {
                continue;
            }
            final MessageInput input = inputState.getStoppable();
            try {
                inputRegistry.stop(input);
            } catch (Exception e) {
                LOG.error("Failed to stop input {} of draining node", input.toIdentifier(), e);
            }
        }
        for (final DrainableInput drainableInput : drainableInputs) {
            try {
                drainableInput.stopForDrain();
            } catch (Exception e) {
                LOG.error("Failed to stop input {} of draining node", drainableInput.getClass().getSimpleName(), e);
            }
        }
        inputsStopped = true;
        LOG.info("Stopped all inputs. The node keeps processing its journals.");
    }

    /**
     * Counts the inputs that are being launched, or that are starting, running or stopping, and the inputs outside
     * the input registry that accept messages.
     */
    private int countRunningInputs() {
        // Read the launches first: a launch that finishes meanwhile leaves its input running or, on a draining node,
        // stopped.
        final Set<String> inputIds = new HashSet<>(inputLauncher.launchingInputIds());
        inputRegistry.stream()
                .filter(inputState -> RUNNING_STATES.contains(inputState.getState()))
                .forEach(inputState -> inputIds.add(inputState.getStoppable().getId()));
        final long acceptingDrainableInputs = drainableInputs.stream().filter(DrainableInput::acceptsMessages).count();
        return inputIds.size() + (int) acceptingDrainableInputs;
    }
}
