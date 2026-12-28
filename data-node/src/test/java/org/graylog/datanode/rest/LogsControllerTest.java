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
package org.graylog.datanode.rest;

import org.apache.logging.log4j.core.Appender;
import org.apache.logging.log4j.core.config.Configuration;
import org.apache.logging.log4j.core.config.DefaultConfiguration;
import org.graylog2.log4j.MemoryAppender;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.graylog.datanode.rest.LogsController.LEGACY_MEMORY_APPENDER_NAME;
import static org.graylog.datanode.rest.LogsController.MEMORY_APPENDER_NAME;

class LogsControllerTest {

    @Test
    void findsMemoryAppender() {
        final Appender appender = memoryAppender(MEMORY_APPENDER_NAME);
        final Configuration configuration = configurationWith(appender, memoryAppender(LEGACY_MEMORY_APPENDER_NAME));

        assertThat(LogsController.findMemoryAppender(configuration)).isSameAs(appender);
    }

    @Test
    void findsMemoryAppenderWithLegacyName() {
        final Appender appender = memoryAppender(LEGACY_MEMORY_APPENDER_NAME);
        final Configuration configuration = configurationWith(appender);

        assertThat(LogsController.findMemoryAppender(configuration)).isSameAs(appender);
    }

    @Test
    void returnsNullWithoutMemoryAppender() {
        assertThat(LogsController.findMemoryAppender(new DefaultConfiguration())).isNull();
    }

    private static Configuration configurationWith(Appender... appenders) {
        final Configuration configuration = new DefaultConfiguration();
        for (Appender appender : appenders) {
            configuration.addAppender(appender);
        }
        return configuration;
    }

    private static Appender memoryAppender(String name) {
        return MemoryAppender.createAppender(null, null, name, null, "1MB", "true");
    }
}
