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
package org.graylog.security.pki;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SanTest {
    @ParameterizedTest
    @ValueSource(strings = {"localhost", "node-1.example.org", "graylog_datanode_1", "*.example.org", "xn--exmple-cua.org"})
    void acceptsAsciiDnsNames(String name) {
        assertThat(San.dns(name)).isEqualTo(new San.Dns(name));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            // U+0161 and U+0135 keep only their low byte in an IA5String, and become "example.org" and "10.0.0.5"
            "ex\u0161mple.org",
            "10.0.0.\u0135",
            "b\u00fccher.example"})
    void rejectsDnsNamesWithCharactersOutsideAscii(String name) {
        assertThatThrownBy(() -> San.dns(name))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("outside ASCII");
    }

    @ParameterizedTest
    @ValueSource(strings = {"10.0.0.5", "::1"})
    void rejectsAnIpAddressAsDnsName(String name) {
        assertThatThrownBy(() -> San.dns(name)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void acceptsAnAsciiEmailAddress() {
        assertThat(San.email("ops@example.org")).isEqualTo(new San.Email("ops@example.org"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"\u00fcser@example.org", "user@ex\u0161mple.org"})
    void rejectsEmailAddressesWithCharactersOutsideAscii(String address) {
        assertThatThrownBy(() -> San.email(address))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("outside ASCII");
    }
}
