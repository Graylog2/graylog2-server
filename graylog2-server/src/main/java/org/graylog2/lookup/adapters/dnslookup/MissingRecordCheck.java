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
package org.graylog2.lookup.adapters.dnslookup;

import io.netty.channel.AddressedEnvelope;
import io.netty.handler.codec.dns.DefaultDnsQuestion;
import io.netty.handler.codec.dns.DefaultDnsRecordDecoder;
import io.netty.handler.codec.dns.DnsQuestion;
import io.netty.handler.codec.dns.DnsRawRecord;
import io.netty.handler.codec.dns.DnsRecordType;
import io.netty.handler.codec.dns.DnsResponse;
import io.netty.handler.codec.dns.DnsResponseCode;
import io.netty.handler.codec.dns.DnsSection;
import io.netty.resolver.dns.DnsNameResolver;
import io.netty.resolver.dns.DnsServerAddressStream;
import io.netty.resolver.dns.DnsServerAddressStreamProvider;
import io.netty.util.concurrent.Future;
import io.netty.util.concurrent.FutureListener;

import java.net.InetSocketAddress;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Asks all name servers in parallel whether a record is missing and takes the first definitive answer.
 * Each instance can only be used once.
 */
class MissingRecordCheck {
    private final DnsNameResolver resolver;
    private final DnsServerAddressStreamProvider nameServerProvider;
    private final DnsRecordType type;

    private final CompletableFuture<Boolean> missing = new CompletableFuture<>();
    private final Set<String> askedNames = ConcurrentHashMap.newKeySet();
    private final AtomicInteger pendingQueries = new AtomicInteger();

    MissingRecordCheck(DnsNameResolver resolver, DnsServerAddressStreamProvider nameServerProvider, DnsRecordType type) {
        this.resolver = resolver;
        this.nameServerProvider = nameServerProvider;
        this.type = type;
    }

    /**
     * @return true if a name server confirmed that the record is missing, false if it exists or no server could tell
     */
    boolean isMissing(String name, long timeoutMillis) throws InterruptedException {
        askAllNameServers(name);
        try {
            return missing.get(timeoutMillis, TimeUnit.MILLISECONDS);
        } catch (ExecutionException | TimeoutException e) {
            return false;
        } finally {
            missing.complete(false); // Stops following CNAMEs.
        }
    }

    private void askAllNameServers(String name) {
        if (missing.isDone() || !askedNames.add(name.toLowerCase(Locale.ROOT))) {
            return;
        }
        final DnsQuestion question = new DefaultDnsQuestion(name, type);
        final DnsServerAddressStream nameServers = nameServerProvider.nameServerAddressStream(question.name());
        pendingQueries.addAndGet(nameServers.size());
        for (int i = 0; i < nameServers.size(); i++) {
            resolver.query(nameServers.next(), question)
                    .addListener((FutureListener<AddressedEnvelope<DnsResponse, InetSocketAddress>>) this::handleResponse);
        }
    }

    private void handleResponse(Future<AddressedEnvelope<DnsResponse, InetSocketAddress>> query) {
        try {
            if (query.isSuccess()) {
                try {
                    evaluate(query.getNow().content());
                } finally {
                    query.getNow().release();
                }
            }
        } finally {
            if (pendingQueries.decrementAndGet() == 0) {
                missing.complete(false);
            }
        }
    }

    private void evaluate(DnsResponse response) {
        if (DnsResponseCode.NXDOMAIN.equals(response.code())) {
            missing.complete(true);
        } else if (DnsResponseCode.NOERROR.equals(response.code())) {
            if (hasRecord(response, DnsSection.ANSWER, type)) {
                missing.complete(false);
            } else if (!response.isTruncated()) {
                evaluateWithoutAnswer(response);
            }
        }
    }

    // See RFC 2308, section 2.2, for the possible forms of a NODATA response.
    private void evaluateWithoutAnswer(DnsResponse response) {
        if (hasRecord(response, DnsSection.AUTHORITY, DnsRecordType.SOA)) {
            missing.complete(true);
            return;
        }
        final Optional<String> aliasTarget = aliasTarget(response);
        if (aliasTarget.isPresent()) {
            // The server may not have been able to look up the target.
            askAllNameServers(aliasTarget.get());
        } else if (!hasRecord(response, DnsSection.AUTHORITY, DnsRecordType.NS)) { // Otherwise it's a referral.
            missing.complete(true);
        }
    }

    private static Optional<String> aliasTarget(DnsResponse response) {
        for (int i = response.count(DnsSection.ANSWER) - 1; i >= 0; i--) {
            if (response.recordAt(DnsSection.ANSWER, i) instanceof DnsRawRecord answer && DnsRecordType.CNAME.equals(answer.type())) {
                return Optional.of(DefaultDnsRecordDecoder.decodeName(answer.content()));
            }
        }
        return Optional.empty();
    }

    private static boolean hasRecord(DnsResponse response, DnsSection section, DnsRecordType type) {
        for (int i = 0; i < response.count(section); i++) {
            if (type.equals(response.recordAt(section, i).type())) {
                return true;
            }
        }
        return false;
    }
}
