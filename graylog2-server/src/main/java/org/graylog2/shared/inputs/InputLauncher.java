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

import com.codahale.metrics.InstrumentedExecutorService;
import com.codahale.metrics.MetricRegistry;
import com.google.common.collect.ConcurrentHashMultiset;
import com.google.common.collect.ImmutableSet;
import com.google.common.collect.Multiset;
import com.google.common.util.concurrent.ThreadFactoryBuilder;
import jakarta.inject.Inject;
import org.graylog2.Configuration;
import org.graylog2.cluster.leader.LeaderElectionService;
import org.graylog2.featureflag.FeatureFlags;
import org.graylog2.inputs.Input;
import org.graylog2.plugin.IOState;
import org.graylog2.plugin.InputFailureRecorder;
import org.graylog2.plugin.ServerStatus;
import org.graylog2.plugin.buffers.InputBuffer;
import org.graylog2.plugin.inputs.MessageInput;
import org.graylog2.shared.metrics.SlidingWindowCounter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;

import static com.codahale.metrics.MetricRegistry.name;
import static com.google.common.base.Preconditions.checkNotNull;

public class InputLauncher {
    private static final Logger LOG = LoggerFactory.getLogger(InputLauncher.class);
    public static final String FAILED_STARTS_METRIC = "failed_starts";
    private static final Duration FAILED_STARTS_WINDOW = Duration.ofMinutes(15);

    private final IOState.Factory<MessageInput> inputStateFactory;
    private final InputBuffer inputBuffer;
    private final PersistedInputs persistedInputs;
    private final InputRegistry inputRegistry;
    private final ExecutorService executor;
    private final Configuration configuration;
    private final LeaderElectionService leaderElectionService;
    private final FeatureFlags featureFlags;
    private final MetricRegistry metricRegistry;
    private final ServerStatus serverStatus;
    // The IDs of the inputs that are being launched, from before the drain check until the launch task has finished.
    private final Multiset<String> launchingInputs = ConcurrentHashMultiset.create();

    @Inject
    public InputLauncher(IOState.Factory<MessageInput> inputStateFactory, InputBuffer inputBuffer, PersistedInputs persistedInputs,
                         InputRegistry inputRegistry, MetricRegistry metricRegistry, Configuration configuration, LeaderElectionService leaderElectionService,
                         FeatureFlags featureFlags, ServerStatus serverStatus) {
        this.serverStatus = serverStatus;
        this.inputStateFactory = inputStateFactory;
        this.inputBuffer = inputBuffer;
        this.persistedInputs = persistedInputs;
        this.inputRegistry = inputRegistry;
        this.executor = executorService(metricRegistry);
        this.configuration = configuration;
        this.leaderElectionService = leaderElectionService;
        this.featureFlags = featureFlags;
        this.metricRegistry = metricRegistry;
    }

    private ExecutorService executorService(final MetricRegistry metricRegistry) {
        final ThreadFactory threadFactory = new ThreadFactoryBuilder().setNameFormat("inputs-%d").build();
        return new InstrumentedExecutorService(
                Executors.newCachedThreadPool(threadFactory),
                metricRegistry,
                name(this.getClass(), "executor-service"));
    }

    public IOState<MessageInput> launch(final MessageInput input) {
        checkNotNull(input);

        final IOState<MessageInput> inputState;
        if (inputRegistry.getInputState(input.getId()) == null) {
            inputState = inputStateFactory.create(input);
            inputRegistry.add(inputState);
            if (featureFlags.isOn("SETUP_MODE") && input.getDesiredState() == IOState.Type.SETUP) {
                inputState.setState(IOState.Type.SETUP);
            }
        } else {
            inputState = inputRegistry.getInputState(input.getId());
            switch (inputState.getState()) {
                case RUNNING, STARTING, FAILING -> {
                    return inputState;
                }
            }
            inputState.setStoppable(input);
        }

        // Do not launch if currently in setup mode
        if (inputState.getState() == IOState.Type.SETUP) {
            return inputState;
        }

        // Count the launch before checking for drain mode, so that a node that starts draining meanwhile waits for it
        // to finish.
        launchingInputs.add(input.getId());

        // A draining node takes no new messages, so its inputs stay stopped until the node is restarted.
        if (serverStatus.isDraining()) {
            launchingInputs.remove(input.getId());
            LOG.info("Not launching input {} because the node is draining.", input.toIdentifier());
            inputState.setState(IOState.Type.STOPPED);
            return inputState;
        }

        executor.submit(new Runnable() {
            @Override
            public void run() {
                try {
                    if (serverStatus.isDraining()) {
                        // The node started draining while the launch was queued.
                        LOG.info("Not launching input {} because the node is draining.", input.toIdentifier());
                        inputState.setState(IOState.Type.STOPPED);
                        return;
                    }
                    LOG.debug("Starting [{}] input {}", input.getClass().getCanonicalName(), input.toIdentifier());
                    input.checkConfiguration();
                    inputState.setState(IOState.Type.STARTING);
                    input.launch(inputBuffer, new InputFailureRecorder(inputState));
                    inputState.setState(IOState.Type.RUNNING);
                    String msg = "Completed starting [" + input.getClass().getCanonicalName() + "] input " + input.toIdentifier();
                    LOG.debug(msg);
                    if (serverStatus.isDraining()) {
                        // The node started draining while the input was launching, possibly after the drain
                        // stopped all inputs.
                        LOG.info("Stopping input {} because the node is draining.", input.toIdentifier());
                        inputRegistry.stop(input);
                    }
                } catch (Exception e) {
                    handleLaunchException(e, inputState);
                } finally {
                    launchingInputs.remove(input.getId());
                }
            }
        });

        return inputState;
    }

    /**
     * Returns the IDs of the inputs that are being launched. While the node is draining, a launch ends with the input
     * stopped, see {@link #launch(MessageInput)}.
     */
    public Set<String> launchingInputIds() {
        return ImmutableSet.copyOf(launchingInputs.elementSet());
    }

    protected void handleLaunchException(Throwable e, IOState<MessageInput> inputState) {
        final MessageInput input = inputState.getStoppable();
        failedStartsCounter(input).inc();

        final String causeMsg = InputStartupErrors.describeFailure(input, e);
        LOG.error("The [{}] input {} misfired. Reason: {}", input.getClass().getCanonicalName(),
                input.toIdentifier(), causeMsg, e);
        inputState.setState(IOState.Type.FAILED, causeMsg);
    }

    private SlidingWindowCounter failedStartsCounter(MessageInput input) {
        final String metricName = name(Input.class, FAILED_STARTS_METRIC, input.getId());
        final var existing = metricRegistry.getMetrics().get(metricName);
        if (existing instanceof SlidingWindowCounter counter) {
            return counter;
        }
        if (existing != null) {
            metricRegistry.remove(metricName);
        }
        return metricRegistry.register(metricName, new SlidingWindowCounter(FAILED_STARTS_WINDOW));
    }

    public void launchAllPersisted() {
        for (MessageInput input : persistedInputs) {
            if (leaderStatusInhibitsLaunch(input)) {
                LOG.info("Not launching 'onlyOnePerCluster' input {} because this node is not the leader.",
                        input.toIdentifier());
                continue;
            }
            if (shouldStartAutomatically(input)) {
                LOG.info("Launching input {} - desired state is {}",
                        input.toIdentifier(), input.getDesiredState());
                input.initialize();
                launch(input);
            } else if (input.getDesiredState().equals(IOState.Type.SETUP)) {
                launch(input);
            } else {
                LOG.info("Not auto-starting input {} - desired state is {}",
                        input.toIdentifier(), input.getDesiredState());
            }
        }
    }


    public boolean shouldStartAutomatically(MessageInput input) {
        return configuration.getAutoRestartInputs() || input.getDesiredState().equals(IOState.Type.RUNNING);
    }

    public boolean leaderStatusInhibitsLaunch(MessageInput input) {
        return input.onlyOnePerCluster() && input.isGlobal() && !leaderElectionService.isLeader();
    }
}
