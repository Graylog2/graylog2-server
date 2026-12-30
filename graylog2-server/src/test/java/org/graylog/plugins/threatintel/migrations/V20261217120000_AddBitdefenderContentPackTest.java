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
package org.graylog.plugins.threatintel.migrations;

import org.graylog2.contentpacks.ContentPackPersistenceService;
import org.graylog2.contentpacks.model.ContentPack;
import org.graylog2.plugin.cluster.ClusterConfigService;
import org.graylog2.shared.bindings.providers.ObjectMapperProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class V20261217120000_AddBitdefenderContentPackTest {
    private ContentPackPersistenceService contentPackPersistenceService;
    private ClusterConfigService clusterConfigService;
    private V20261217120000_AddBitdefenderContentPack migration;

    @BeforeEach
    void setUp() {
        contentPackPersistenceService = mock(ContentPackPersistenceService.class);
        clusterConfigService = mock(ClusterConfigService.class);
        migration = new V20261217120000_AddBitdefenderContentPack(contentPackPersistenceService,
                new ObjectMapperProvider().get(), clusterConfigService);
    }

    @Test
    void addsContentPackToLibrary() {
        when(contentPackPersistenceService.insert(any())).thenAnswer(invocation -> Optional.of(invocation.getArgument(0)));

        migration.upgrade();

        final ArgumentCaptor<ContentPack> contentPack = ArgumentCaptor.forClass(ContentPack.class);
        verify(contentPackPersistenceService).insert(contentPack.capture());
        assertThat(contentPack.getValue().revision()).isEqualTo(1);
        verify(clusterConfigService).write(new V20261217120000_AddBitdefenderContentPack.MigrationCompleted(1));
    }

    @Test
    void skipsRevisionThatWasAlreadyAdded() {
        when(clusterConfigService.get(V20261217120000_AddBitdefenderContentPack.MigrationCompleted.class))
                .thenReturn(new V20261217120000_AddBitdefenderContentPack.MigrationCompleted(1));

        migration.upgrade();

        verify(contentPackPersistenceService, never()).insert(any());
    }
}
