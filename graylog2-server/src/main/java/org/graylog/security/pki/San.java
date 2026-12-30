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

import com.google.common.base.CharMatcher;
import com.google.common.net.InetAddresses;

import java.net.InetAddress;

import static org.graylog2.shared.utilities.StringUtils.f;

/**
 * A subject alternative name. Typed, so an IP address cannot end up as a DNS name.
 */
public sealed interface San permits San.Dns, San.Ip, San.Email {

    record Dns(String name) implements San {
        /**
         * @throws IllegalArgumentException if the name holds a character outside ASCII. A certificate stores the
         *                                  name as ASCII, so such a character would end up as a different one.
         */
        public Dns {
            if (name == null || name.isBlank()) {
                throw new IllegalArgumentException("DNS name must not be blank");
            }
            requireAscii(name);
            if (InetAddresses.isInetAddress(name)) {
                throw new IllegalArgumentException("An IP address must be an IP subject alternative name, not a DNS name");
            }
        }
    }

    record Ip(InetAddress address) implements San {
        public Ip {
            if (address == null) {
                throw new IllegalArgumentException("IP address must not be null");
            }
        }
    }

    record Email(String address) implements San {
        /**
         * @throws IllegalArgumentException if the address holds a character outside ASCII
         */
        public Email {
            if (address == null || address.isBlank()) {
                throw new IllegalArgumentException("Email address must not be blank");
            }
            requireAscii(address);
        }
    }

    private static void requireAscii(String value) {
        if (!CharMatcher.ascii().matchesAllOf(value)) {
            throw new IllegalArgumentException(f("<%s> holds characters outside ASCII", value));
        }
    }

    static San dns(String name) {
        return new Dns(name);
    }

    static San ip(InetAddress address) {
        return new Ip(address);
    }

    /**
     * @param literal an IPv4 or IPv6 address literal. Host names are rejected, nothing is resolved.
     */
    static San ip(String literal) {
        return new Ip(InetAddresses.forString(literal));
    }

    static San email(String address) {
        return new Email(address);
    }
}
