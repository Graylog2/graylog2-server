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
package org.graylog.datanode.metrics;

import org.graylog.datanode.Configuration;
import org.graylog2.indexer.datastream.DataStreamAdapter;
import org.graylog2.indexer.datastream.DataStreamServiceImpl;
import org.graylog2.indexer.datastream.Policy;
import org.graylog2.indexer.fieldtypes.IndexFieldTypesService;
import org.graylog2.indexer.indices.Template;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class MetricsRollupTargetTest {

    /**
     * The template of the metrics stream only allows data streams. OpenSearch refuses to create the rollup target, which
     * is a plain index, if its name matches the template. Then the rollup fails and old metrics are never deleted.
     *
     * @see <a href="https://github.com/Graylog2/graylog2-server/issues/27834">#27834</a>
     */
    @Test
    void defaultRollupTargetIsNotMatchedByDataStreamTemplate() {
        final Configuration configuration = new Configuration();
        final DataStreamAdapter dataStreamAdapter = mock(DataStreamAdapter.class);

        new DataStreamServiceImpl(dataStreamAdapter, mock(IndexFieldTypesService.class), 0)
                .createDataStream(configuration.getMetricsStream(), configuration.getMetricsTimestamp(), Map.of(), mock(Policy.class));

        final ArgumentCaptor<Template> template = ArgumentCaptor.forClass(Template.class);
        verify(dataStreamAdapter).ensureDataStreamTemplate(any(), template.capture(), any());
        assertThat(template.getValue().indexPatterns())
                .isNotEmpty()
                .noneMatch(pattern -> configuration.getMetricsDailyIndex().matches(pattern.replace("*", ".*")));
    }
}
