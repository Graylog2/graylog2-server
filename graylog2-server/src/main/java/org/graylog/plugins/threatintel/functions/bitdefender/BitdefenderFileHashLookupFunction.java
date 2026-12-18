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
package org.graylog.plugins.threatintel.functions.bitdefender;

import jakarta.inject.Inject;
import org.graylog.plugins.threatintel.adapters.bitdefender.BitdefenderIntelDataAdapter.Indicator;
import org.graylog2.lookup.LookupTableService;

public class BitdefenderFileHashLookupFunction extends AbstractBitdefenderLookupFunction {
    public static final String NAME = "bitdefender_lookup_hash";

    @Inject
    public BitdefenderFileHashLookupFunction(LookupTableService lookupTableService) {
        super(lookupTableService, Indicator.FILE, BitdefenderLookupTables.FILE, "hash", "The MD5, SHA-1 or SHA-256 hash of a file.");
    }

    @Override
    String name() {
        return NAME;
    }

    @Override
    String description() {
        return "Look up Bitdefender threat intelligence for a file hash. Returns bitdefender_* fields for use with set_fields().";
    }
}
