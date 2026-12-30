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

public class BitdefenderUrlLookupFunction extends AbstractBitdefenderLookupFunction {
    public static final String NAME = "bitdefender_lookup_url";

    @Inject
    public BitdefenderUrlLookupFunction(LookupTableService lookupTableService) {
        super(lookupTableService, Indicator.URL, BitdefenderLookupTables.URL, "url", "The URL to look up, with or without the scheme. Example: https://example.com/path");
    }

    @Override
    String name() {
        return NAME;
    }

    @Override
    String description() {
        return "Look up the Bitdefender verdict and web categories for a URL. Returns bitdefender_* fields for use with set_fields().";
    }
}
