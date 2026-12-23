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

package org.graylog2.periodical;

import com.codahale.metrics.MetricRegistry;
import org.graylog2.Configuration;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class NodeMetricPeriodicalTest {

    @Test
    void doesNotStartWhenNativeSystemStatsCollectorIsDisabled() {
        final Configuration configuration = mock(Configuration.class);
        when(configuration.isDisableNativeSystemStatsCollector()).thenReturn(true);

        final NodeMetricPeriodical periodical =
                new NodeMetricPeriodical(new MetricRegistry(), configuration);

        assertThat(periodical.startOnThisNode()).isFalse();
    }

    @Test
    void startsWhenNativeSystemStatsCollectorIsEnabled() {
        final Configuration configuration = mock(Configuration.class);
        when(configuration.isDisableNativeSystemStatsCollector()).thenReturn(false);

        final NodeMetricPeriodical periodical =
                new NodeMetricPeriodical(new MetricRegistry(), configuration);

        assertThat(periodical.startOnThisNode()).isTrue();
    }

    @Test
    void doesNotRegisterCpuMetricWhenNativeSystemStatsCollectorIsDisabled() {
        final Configuration configuration = mock(Configuration.class);
        when(configuration.isDisableNativeSystemStatsCollector()).thenReturn(true);

        final MetricRegistry metricRegistry = new MetricRegistry();
        final NodeMetricPeriodical periodical =
                new NodeMetricPeriodical(metricRegistry, configuration);

        periodical.initialize();

        assertThat(metricRegistry.getMetrics())
                .doesNotContainKey("org.graylog2.system.cpu.percent");
    }
}
