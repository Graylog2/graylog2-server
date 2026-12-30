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


import com.google.common.net.InternetDomainName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.time.Duration;
import java.util.concurrent.ExecutionException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;


public class DnsClientTest {

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void missingRecordIsConfirmedWhenAnotherNameServerDoesNotAnswer(boolean silentServerFirst) throws Exception {
        try (FakeDnsServer dnsServer = new FakeDnsServer();
             DatagramSocket silentServer = new DatagramSocket(0, InetAddress.getLoopbackAddress())) {
            final String silentAddress = "127.0.0.1:" + silentServer.getLocalPort();
            final DnsClient dnsClient = new DnsClient(500, 5000);
            dnsClient.start(silentServerFirst
                    ? silentAddress + "," + dnsServer.address()
                    : dnsServer.address() + "," + silentAddress);
            try {
                final long start = System.nanoTime();
                assertThatThrownBy(() -> dnsClient.resolveIPv6AddressForHostname("dual.graylog.test", false))
                        .isInstanceOf(UnknownHostException.class);
                // The silent server may cost one query timeout, but not a second one for the confirmation.
                assertThat(Duration.ofNanos(System.nanoTime() - start)).isLessThan(Duration.ofMillis(950));
            } finally {
                dnsClient.stop();
            }
        }
    }

    @Test
    void missingRecordIsConfirmedWhenTheRequestTimesOut() throws Exception {
        try (FakeDnsServer dnsServer = new FakeDnsServer();
             DatagramSocket silentServer = new DatagramSocket(0, InetAddress.getLoopbackAddress())) {
            // The request timeout is only 100 ms above the query timeout, so a slow and a silent server exceed it.
            final DnsClient dnsClient = new DnsClient(500);
            dnsClient.start(dnsServer.address() + ",127.0.0.1:" + silentServer.getLocalPort());
            try {
                assertThatThrownBy(() -> dnsClient.resolveIPv6AddressForHostname("slow.graylog.test", false))
                        .isInstanceOf(UnknownHostException.class);
            } finally {
                dnsClient.stop();
            }
        }
    }

    @Test
    void queryTimeoutIsNotTreatedAsMissingRecord() throws Exception {
        try (FakeDnsServer dnsServer = new FakeDnsServer()) {
            // The request timeout is far above the query timeout, so the resolver's own timeout always fires first.
            final DnsClient dnsClient = new DnsClient(200, 5000);
            dnsClient.start(dnsServer.address());
            try {
                assertThatThrownBy(() -> dnsClient.resolveIPv4AddressForHostname("silent.graylog.test", false))
                        .isInstanceOf(ExecutionException.class)
                        .hasCauseInstanceOf(UnknownHostException.class);
            } finally {
                dnsClient.stop();
            }
        }
    }

    @Test
    public void testReverseIpFormat() {

        DnsClient dnsClient = new DnsClient(5000);

        // Test IPv4 reverse format.
        assertEquals("40.30.20.10.in-addr.arpa.", dnsClient.getInverseAddressFormat("10.20.30.40"));

        // Test IPv6 reverse format.
        assertEquals("1.0.0.b.1.a.7.0.0.0.0.0.0.0.0.0.0.1.0.0.0.0.8.0.0.8.8.a.4.0.6.2.ip6.arpa.",
                     dnsClient.getInverseAddressFormat("2604:a880:800:10::7a1:b001"));
    }

    @Test
    public void testValidIp4Address() {

        assertTrue(DnsClient.isIp4Address("8.8.8.8"));
        assertTrue(DnsClient.isIp4Address("127.0.0.1"));
        assertFalse(DnsClient.isIp4Address("t127.0.0.1"));
        assertFalse(DnsClient.isIp4Address("google.com"));
    }

    @Test
    public void testValidIp6Address() {

        assertTrue(DnsClient.isIp6Address("2607:f8b0:4000:812::200e"));
        assertTrue(DnsClient.isIp6Address("2606:2800:220:1:248:1893:25c8:1946"));
        assertFalse(DnsClient.isIp6Address("t2606:2800:220:1:248:1893:25c8:1946"));
        assertFalse(DnsClient.isIp6Address("google.com"));
    }

    @Test
    public void testValidCommaSeparatedIps() {

        assertTrue(DnsClient.allIpAddressesValid("8.8.4.4:53, 8.8.8.8")); // Custom port.
        assertTrue(DnsClient.allIpAddressesValid("8.8.4.4, ")); // Extra comma
        assertTrue(DnsClient.allIpAddressesValid("8.8.4.4")); // Pure IP
        assertFalse(DnsClient.allIpAddressesValid("8.8.4.4dfs:53, 8.8.4.4:59")); // Not an IP address
        assertFalse(DnsClient.allIpAddressesValid("8.8.4.4 8.8.8.8")); // No comma separator
        assertFalse(DnsClient.allIpAddressesValid("8.8.4.4, google.com")); // Hostname is not an IP address
    }

    @Test
    public void testValidHostname() {

        assertTrue(DnsClient.isHostName("google.com"));
        assertTrue(DnsClient.isHostName("api.graylog.com"));
        assertFalse(DnsClient.isHostName("http://api.graylog.com")); // Prefix not allowed
        assertFalse(DnsClient.isHostName("api.graylog.com/10")); // URL params not allowed
        assertFalse(DnsClient.isHostName("api.graylog.com?name=dano")); // Query strings not allowed.
    }

    /**
     * This test ensures that Google Guava domain parsing is working as expected (helps add protection for if
     * the Guava dependency is upgraded in the future.)
     */
    @Test
    public void testExtractShortDomain() {

        // Verify that Google Guava correctly returns just the top domain for multi-level TLDs.
        // Eg. lb01.store.amazon.co.uk should resolve to just amazon.co.uk
        InternetDomainName internetDomainName = InternetDomainName.from("lb01.store.amazon.co.uk");
        assertEquals("amazon.co.uk", internetDomainName.topDomainUnderRegistrySuffix().toString());
    }

    /**
     * The logic that parses reverse lookup domains is complex, so it needs to be tested.
     */
    @Test
    public void testParseReverseLookupDomain() {

        // Test all of the types of domains that parsing is performed for.
        PtrDnsAnswer result = buildReverseLookupDomainTest("subdomain.test.co.uk");
        assertEquals("subdomain.test.co.uk", result.fullDomain());
        assertEquals("test.co.uk", result.domain());

        result = buildReverseLookupDomainTest("subdomain.test.com");
        assertEquals("subdomain.test.com", result.fullDomain());
        assertEquals("test.com", result.domain());

        // Test some completely bogus domain to verify that the manual domain parsing is exercised.
        result = buildReverseLookupDomainTest("blah.blahblah.lala.blaaa");
        assertEquals("blah.blahblah.lala.blaaa", result.fullDomain());
        assertEquals("lala.blaaa", result.domain());

        // Test a single word domain
        result = buildReverseLookupDomainTest("HahaOneWordDomainTryingToBreakTheSoftware");
        assertEquals("HahaOneWordDomainTryingToBreakTheSoftware", result.fullDomain());
        assertEquals("HahaOneWordDomainTryingToBreakTheSoftware", result.domain());
    }

    private PtrDnsAnswer buildReverseLookupDomainTest(String hostname) {

        PtrDnsAnswer.Builder builder = PtrDnsAnswer.builder();
        builder.dnsTTL(1L);
        DnsClient.parseReverseLookupDomain(builder, hostname);

        return builder.build();
    }
}
