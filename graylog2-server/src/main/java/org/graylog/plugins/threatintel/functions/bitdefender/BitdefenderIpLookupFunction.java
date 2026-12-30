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

public class BitdefenderIpLookupFunction extends AbstractBitdefenderLookupFunction {
    public static final String NAME = "bitdefender_lookup_ip";

    @Inject
    public BitdefenderIpLookupFunction(LookupTableService lookupTableService) {
        super(lookupTableService, Indicator.IP, BitdefenderLookupTables.IP, "ip_address", "The IPv4 or IPv6 address to look up. Private and reserved addresses are skipped.");
    }

    @Override
    String name() {
        return NAME;
    }

    @Override
    String description() {
        return "Look up Bitdefender threat intelligence for an IP address. Returns bitdefender_* fields for use with set_fields().";
    }
}
