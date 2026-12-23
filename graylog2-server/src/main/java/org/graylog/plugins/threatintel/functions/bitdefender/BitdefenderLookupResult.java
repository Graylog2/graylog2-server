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

import com.google.common.collect.ForwardingMap;
import com.google.common.collect.ImmutableMap;

import java.util.Map;

/**
 * Result of the Bitdefender pipeline functions. A flat map of {@code bitdefender_*} fields that can be added to a
 * message with {@code set_fields()}.
 */
public class BitdefenderLookupResult extends ForwardingMap<String, Object> {
    public static final String THREAT_INDICATED = "bitdefender_threat_indicated";

    static final BitdefenderLookupResult EMPTY = new BitdefenderLookupResult(ImmutableMap.of());

    private final ImmutableMap<String, Object> results;

    BitdefenderLookupResult(ImmutableMap<String, Object> results) {
        this.results = results;
    }

    public Map<String, Object> getResults() {
        return results;
    }

    @Override
    protected Map<String, Object> delegate() {
        return results;
    }
}
