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

import org.graylog.plugins.pipelineprocessor.EvaluationContext;
import org.graylog.plugins.pipelineprocessor.ast.functions.AbstractFunction;
import org.graylog.plugins.pipelineprocessor.ast.functions.FunctionArgs;
import org.graylog.plugins.pipelineprocessor.ast.functions.FunctionDescriptor;
import org.graylog.plugins.pipelineprocessor.ast.functions.ParameterDescriptor;
import org.graylog.plugins.threatintel.adapters.bitdefender.BitdefenderIntelDataAdapter.Indicator;
import org.graylog2.lookup.LookupTableService;
import org.graylog2.plugin.lookup.LookupResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Map;

/**
 * Base class for the Bitdefender Intelligence API pipeline functions. Looks up the value in the Bitdefender lookup
 * table for the indicator type and returns the record as flat {@code bitdefender_*} fields.
 * <p>
 * Lookup errors (e.g. an invalid API token or a network problem) are logged by the data adapter and result in an
 * empty result, so message processing is never interrupted.
 */
abstract class AbstractBitdefenderLookupFunction extends AbstractFunction<BitdefenderLookupResult> {
    private static final Logger LOG = LoggerFactory.getLogger(AbstractBitdefenderLookupFunction.class);

    private final Indicator indicator;
    private final String lookupTableName;
    private final LookupTableService.Function lookupFunction;
    private final ParameterDescriptor<String, String> valueParam;

    AbstractBitdefenderLookupFunction(LookupTableService lookupTableService,
                                      Indicator indicator,
                                      String lookupTableName,
                                      String parameterName,
                                      String parameterDescription) {
        this.indicator = indicator;
        this.lookupTableName = lookupTableName;
        this.lookupFunction = lookupTableService.newBuilder().lookupTable(lookupTableName).build();
        this.valueParam = ParameterDescriptor.string(parameterName).description(parameterDescription).build();
    }

    abstract String name();

    abstract String description();

    @Override
    public BitdefenderLookupResult evaluate(FunctionArgs args, EvaluationContext context) {
        final String value = valueParam.optional(args, context).orElse(null);
        if (value == null || value.isBlank()) {
            return BitdefenderLookupResult.EMPTY;
        }

        final LookupResult result = lookupFunction.lookup(value.trim());
        if (result == null || result.isEmpty()) {
            return BitdefenderLookupResult.EMPTY;
        }
        if (result.hasError()) {
            LOG.debug("Bitdefender lookup in table <{}> for <{}> failed: {}", lookupTableName, value, result.singleValue());
            return BitdefenderLookupResult.EMPTY;
        }
        final Map<Object, Object> record = result.multiValue();
        if (record == null) {
            return BitdefenderLookupResult.EMPTY;
        }
        return new BitdefenderLookupResult(BitdefenderFieldMapper.map(indicator, record));
    }

    @Override
    public FunctionDescriptor<BitdefenderLookupResult> descriptor() {
        return FunctionDescriptor.<BitdefenderLookupResult>builder()
                .name(name())
                .description(description())
                .params(valueParam)
                .returnType(BitdefenderLookupResult.class)
                .build();
    }
}
