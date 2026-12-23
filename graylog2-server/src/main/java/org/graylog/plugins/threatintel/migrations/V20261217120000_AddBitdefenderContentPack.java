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

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.common.annotations.VisibleForTesting;
import jakarta.inject.Inject;
import org.graylog2.contentpacks.ContentPackPersistenceService;
import org.graylog2.contentpacks.model.ContentPack;
import org.graylog2.migrations.Migration;
import org.graylog2.plugin.cluster.ClusterConfigService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.net.URL;
import java.time.ZonedDateTime;

/**
 * Adds the Bitdefender Threat Intelligence content pack to the content pack library. The pack is <b>not</b>
 * installed: installing it requires a Bitdefender API token, which the administrator enters as a content pack
 * parameter in System / Content Packs.
 * <p>
 * The added revision is recorded, so a newer revision shipped with a later Graylog version is added on upgrade,
 * while a pack that an administrator deleted from the library is not re-added on every restart.
 */
public class V20261217120000_AddBitdefenderContentPack extends Migration {
    private static final Logger LOG = LoggerFactory.getLogger(V20261217120000_AddBitdefenderContentPack.class);
    @VisibleForTesting
    static final String CONTENT_PACK_RESOURCE = "/org/graylog/plugins/threatintel/contentpacks/bitdefender-threat-intelligence-content-pack.json";

    private final ContentPackPersistenceService contentPackPersistenceService;
    private final ObjectMapper objectMapper;
    private final ClusterConfigService clusterConfigService;

    @Inject
    public V20261217120000_AddBitdefenderContentPack(final ContentPackPersistenceService contentPackPersistenceService,
                                                     final ObjectMapper objectMapper,
                                                     final ClusterConfigService clusterConfigService) {
        this.contentPackPersistenceService = contentPackPersistenceService;
        this.objectMapper = objectMapper;
        this.clusterConfigService = clusterConfigService;
    }

    @Override
    public ZonedDateTime createdAt() {
        return ZonedDateTime.parse("2026-12-17T12:00:00Z");
    }

    @Override
    public void upgrade() {
        final ContentPack contentPack;
        try {
            final URL resource = V20261217120000_AddBitdefenderContentPack.class.getResource(CONTENT_PACK_RESOURCE);
            if (resource == null) {
                LOG.error("Bitdefender content pack resource <{}> not found.", CONTENT_PACK_RESOURCE);
                return;
            }
            contentPack = objectMapper.readValue(resource, ContentPack.class);
        } catch (IOException e) {
            LOG.error("Unable to read the Bitdefender threat intelligence content pack", e);
            return;
        }

        final MigrationCompleted completed = clusterConfigService.get(MigrationCompleted.class);
        if (completed != null && completed.revision() >= contentPack.revision()) {
            LOG.debug("Bitdefender content pack revision {} already added.", completed.revision());
            return;
        }

        contentPackPersistenceService.insert(contentPack).ifPresentOrElse(
                pack -> LOG.info("Added Bitdefender threat intelligence content pack (revision {}) to the content pack library.", pack.revision()),
                () -> LOG.debug("Bitdefender content pack revision {} already exists in the library.", contentPack.revision()));
        clusterConfigService.write(new MigrationCompleted(contentPack.revision()));
    }

    public record MigrationCompleted(@JsonProperty("revision") int revision) {}
}
