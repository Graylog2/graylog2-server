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

import com.google.common.net.InetAddresses;

import java.net.InetAddress;

/**
 * A subject alternative name. Typed, so an IP address cannot end up as a DNS name.
 */
public sealed interface San permits San.Dns, San.Ip, San.Email {

    record Dns(String name) implements San {
        public Dns {
            if (name == null || name.isBlank()) {
                throw new IllegalArgumentException("DNS name must not be blank");
            }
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
        public Email {
            if (address == null || address.isBlank()) {
                throw new IllegalArgumentException("Email address must not be blank");
            }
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
