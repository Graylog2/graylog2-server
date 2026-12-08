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
package org.graylog2.datatiering;

import org.graylog2.datatiering.fallback.FallbackDataTieringConfig;
import org.graylog2.datatiering.fallback.PlaceholderDataTieringConfig;
import org.graylog2.datatiering.hotonly.HotOnlyDataTieringConfig;
import org.joda.time.Period;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DataTieringConfigTest {
    private static final Period MIN = Period.days(30);
    private static final Period MAX = Period.days(40);

    @Test
    void copiesAHotOnlyConfigWithOtherLifetimes() {
        final DataTieringConfig config = HotOnlyDataTieringConfig.builder()
                .indexLifetimeMin(Period.days(1)).indexLifetimeMax(Period.days(2)).build();

        assertThat(config.withIndexLifetimes(MIN, MAX)).isEqualTo(HotOnlyDataTieringConfig.builder()
                .indexLifetimeMin(MIN).indexLifetimeMax(MAX).build());
    }

    @Test
    void keepsTheOtherSettingsOfAFallbackConfig() {
        final DataTieringConfig config = FallbackDataTieringConfig.create(Period.days(1), Period.days(2), true,
                Period.days(3));

        assertThat(config.withIndexLifetimes(MIN, MAX))
                .isEqualTo(FallbackDataTieringConfig.create(MIN, MAX, true, Period.days(3)));
    }

    @Test
    void refusesToGiveAPlaceholderLifetimes() {
        assertThatThrownBy(() -> new PlaceholderDataTieringConfig().withIndexLifetimes(MIN, MAX))
                .isInstanceOf(UnsupportedOperationException.class);
    }
}
