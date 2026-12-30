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
import org.graylog.plugins.pipelineprocessor.EvaluationContext;
import org.graylog.plugins.pipelineprocessor.ast.functions.FunctionArgs;
import org.graylog.plugins.pipelineprocessor.ast.functions.FunctionDescriptor;
import org.graylog.plugins.pipelineprocessor.ast.functions.ParameterDescriptor;
import org.graylog.plugins.threatintel.functions.GenericLookupResult;
import org.graylog.plugins.threatintel.functions.misc.LookupTableFunction;
import org.graylog2.lookup.LookupTableService;
import org.graylog2.plugin.lookup.LookupResult;

/**
 * Matches an IP address against the locally cached Bitdefender IP Blocklist. Cheap enough to run on every message,
 * and part of the global {@code threat_intel_lookup_ip} function when enabled in the threat intel configuration.
 */
public class BitdefenderBlocklistIpLookupFunction extends LookupTableFunction<GenericLookupResult> {
    public static final String NAME = "bitdefender_blocklist_lookup_ip";
    private static final String VALUE = "ip_address";

    private final ParameterDescriptor<String, String> valueParam = ParameterDescriptor.string(VALUE)
            .description("The IP address to match against the Bitdefender IP Blocklist.")
            .build();
    private final LookupTableService.Function lookupFunction;

    @Inject
    public BitdefenderBlocklistIpLookupFunction(LookupTableService lookupTableService) {
        this.lookupFunction = lookupTableService.newBuilder().lookupTable(BitdefenderLookupTables.IP_BLOCKLIST).build();
    }

    @Override
    public GenericLookupResult evaluate(FunctionArgs args, EvaluationContext context) {
        final String ip = valueParam.optional(args, context).orElse(null);
        if (ip == null || ip.isBlank()) {
            return GenericLookupResult.FALSE;
        }
        final LookupResult result = lookupFunction.lookup(ip.trim());
        if (result != null && !result.isEmpty() && Boolean.TRUE.equals(result.singleValue())) {
            return GenericLookupResult.TRUE;
        }
        return GenericLookupResult.FALSE;
    }

    @Override
    public FunctionDescriptor<GenericLookupResult> descriptor() {
        return FunctionDescriptor.<GenericLookupResult>builder()
                .name(NAME)
                .description("Match an IP address against the Bitdefender IP Blocklist.")
                .params(valueParam)
                .returnType(GenericLookupResult.class)
                .build();
    }
}
