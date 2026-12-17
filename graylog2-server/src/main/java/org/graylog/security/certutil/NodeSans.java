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
package org.graylog.security.certutil;

import org.graylog.security.pki.IssuanceRejectedException;
import org.graylog.security.pki.San;
import org.graylog.security.pki.VerifiedCsr;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;

import static org.graylog2.shared.utilities.StringUtils.f;

/**
 * Computes the subject alternative names of a Data Node certificate from the node's CSR.
 * <p>
 * The result is what Data Node certificates have always carried, and OpenSearch only hot-reloads a renewed
 * certificate whose names are the same as before:
 * <ul>
 *   <li>the DNS, IP and email names the CSR asks for</li>
 *   <li>for each DNS name, the address it resolves to on this server, if it resolves</li>
 *   <li>{@code localhost}, {@code 127.0.0.1} and {@code ::1}</li>
 * </ul>
 * A CSR that asks for no names gets none, not even the localhost entries.
 */
public final class NodeSans {
    private static final List<San> LOCALHOST = List.of(San.dns("localhost"), San.ip("127.0.0.1"), San.ip("::1"));

    private final Function<String, Optional<InetAddress>> resolver;

    public NodeSans() {
        this(NodeSans::resolve);
    }

    NodeSans(Function<String, Optional<InetAddress>> resolver) {
        this.resolver = resolver;
    }

    /**
     * @return the names for the certificate, without duplicates: each requested name in the CSR's order, a DNS
     * name directly followed by its address, then the localhost entries. Empty if the CSR asks for none.
     * @throws IssuanceRejectedException if the CSR asks for a name a certificate cannot carry
     */
    public List<San> forCsr(VerifiedCsr csr) {
        final List<San> requested;
        try {
            requested = csr.requestedSans();
        } catch (IllegalArgumentException e) {
            throw new IssuanceRejectedException(f("The CSR asks for an unusable subject alternative name: %s", e.getMessage()));
        }
        if (requested.isEmpty()) {
            return List.of();
        }
        final Set<San> names = new LinkedHashSet<>();
        for (final San san : requested) {
            names.add(san);
            if (san instanceof San.Dns(String name)) {
                resolver.apply(name).map(San::ip).ifPresent(names::add);
            }
        }
        names.addAll(LOCALHOST);
        return List.copyOf(names);
    }

    private static Optional<InetAddress> resolve(String name) {
        try {
            return Optional.of(InetAddress.getByName(name));
        } catch (UnknownHostException e) {
            return Optional.empty();
        }
    }
}
