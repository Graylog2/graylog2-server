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
package org.graylog.plugins.threatintel.adapters.bitdefender;

import com.google.common.net.InetAddresses;
import org.apache.commons.validator.routines.InetAddressValidator;
import org.graylog2.utilities.ReservedIpChecker;

import java.net.Inet4Address;
import java.net.Inet6Address;
import java.net.InetAddress;

/**
 * IP address helpers for the Bitdefender adapters. None of the methods perform DNS lookups.
 */
final class IpAddresses {
    private static final InetAddressValidator VALIDATOR = InetAddressValidator.getInstance();

    private IpAddresses() {
    }

    static boolean isValid(String ip) {
        return ip != null && VALIDATOR.isValid(ip);
    }

    /**
     * Returns the canonical text representation of a valid IP address so that, for example, differently
     * formatted IPv6 addresses map to the same lookup key. Returns {@code null} for invalid addresses.
     */
    static String canonicalize(String ip) {
        if (!isValid(ip)) {
            return null;
        }
        return InetAddresses.toAddrString(InetAddresses.forString(ip));
    }

    /**
     * Returns {@code true} if the address is publicly routable, i.e. it is worth asking Bitdefender about it.
     * Private, loopback, link-local, multicast, unique-local (IPv6) and other reserved ranges return {@code false}.
     */
    static boolean isPublic(String ip) {
        if (!isValid(ip)) {
            return false;
        }
        final InetAddress address = InetAddresses.forString(ip);
        if (address.isAnyLocalAddress() || address.isLoopbackAddress() || address.isLinkLocalAddress()
                || address.isSiteLocalAddress() || address.isMulticastAddress()) {
            return false;
        }
        if (address instanceof Inet4Address) {
            return !ReservedIpChecker.getInstance().isReservedIpAddress(ip);
        }
        if (address instanceof Inet6Address) {
            // fc00::/7 unique local addresses
            return (address.getAddress()[0] & 0xfe) != 0xfc;
        }
        return true;
    }
}
