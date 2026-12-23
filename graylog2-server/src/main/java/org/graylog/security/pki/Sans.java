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

import org.bouncycastle.asn1.ASN1OctetString;
import org.bouncycastle.asn1.DEROctetString;
import org.bouncycastle.asn1.x509.GeneralName;
import org.bouncycastle.asn1.x509.GeneralNames;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.ArrayList;
import java.util.List;

/**
 * Converts between {@link San} and its ASN.1 form.
 */
final class Sans {
    private Sans() {
    }

    static GeneralNames toGeneralNames(List<San> sans) {
        final GeneralName[] names = sans.stream().map(Sans::toGeneralName).toArray(GeneralName[]::new);
        return new GeneralNames(names);
    }

    private static GeneralName toGeneralName(San san) {
        return switch (san) {
            case San.Dns dns -> new GeneralName(GeneralName.dNSName, dns.name());
            case San.Ip ip -> new GeneralName(GeneralName.iPAddress, new DEROctetString(ip.address().getAddress()));
            case San.Email email -> new GeneralName(GeneralName.rfc822Name, email.address());
        };
    }

    /**
     * @return the DNS, IP and email names. Other name types are left out.
     */
    static List<San> fromGeneralNames(GeneralNames generalNames) {
        final List<San> sans = new ArrayList<>();
        for (final GeneralName name : generalNames.getNames()) {
            switch (name.getTagNo()) {
                case GeneralName.dNSName -> sans.add(San.dns(name.getName().toString()));
                case GeneralName.rfc822Name -> sans.add(San.email(name.getName().toString()));
                case GeneralName.iPAddress -> {
                    try {
                        sans.add(San.ip(InetAddress.getByAddress(ASN1OctetString.getInstance(name.getName()).getOctets())));
                    } catch (UnknownHostException e) {
                        throw new IllegalArgumentException("Malformed IP address in subject alternative name", e);
                    }
                }
                default -> {
                    // not a name type this core issues
                }
            }
        }
        return List.copyOf(sans);
    }
}
