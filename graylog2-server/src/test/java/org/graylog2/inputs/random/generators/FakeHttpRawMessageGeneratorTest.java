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
package org.graylog2.inputs.random.generators;

import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.assertj.core.api.Assertions.assertThat;

public class FakeHttpRawMessageGeneratorTest {

    @Test
    public void rateDeviationWithZeroDeviationReturnsValueUnchanged() {
        // Regression test for #28719: a deviation of 0 is accepted by the
        // input configuration, but Random.nextInt(0) threw and killed the
        // generator thread, so the input never generated messages.
        assertThat(FakeHttpRawMessageGenerator.rateDeviation(1000, 0, new Random(42)))
                .isEqualTo(1000);
    }

    @Test
    public void rateDeviationWithNegativeDeviationReturnsValueUnchanged() {
        assertThat(FakeHttpRawMessageGenerator.rateDeviation(1000, -5, new Random(42)))
                .isEqualTo(1000);
    }

    @Test
    public void rateDeviationWithZeroValueAndZeroDeviationReturnsOne() {
        assertThat(FakeHttpRawMessageGenerator.rateDeviation(0, 0, new Random(42)))
                .isEqualTo(1);
    }

    @Test
    public void rateDeviationStaysWithinDeviationBounds() {
        final Random rand = new Random(42);
        for (int i = 0; i < 10_000; i++) {
            assertThat(FakeHttpRawMessageGenerator.rateDeviation(1000, 10, rand))
                    .isBetween(900, 1100);
        }
    }
}
