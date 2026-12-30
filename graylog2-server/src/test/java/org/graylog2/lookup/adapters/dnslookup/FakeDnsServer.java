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

import io.netty.bootstrap.Bootstrap;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.Channel;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelInitializer;
import io.netty.channel.SimpleChannelInboundHandler;
import io.netty.channel.nio.NioEventLoopGroup;
import io.netty.channel.socket.nio.NioDatagramChannel;
import io.netty.handler.codec.dns.DatagramDnsQuery;
import io.netty.handler.codec.dns.DatagramDnsQueryDecoder;
import io.netty.handler.codec.dns.DatagramDnsResponse;
import io.netty.handler.codec.dns.DatagramDnsResponseEncoder;
import io.netty.handler.codec.dns.DefaultDnsRawRecord;
import io.netty.handler.codec.dns.DnsOpCode;
import io.netty.handler.codec.dns.DnsQuestion;
import io.netty.handler.codec.dns.DnsRecordType;
import io.netty.handler.codec.dns.DnsResponseCode;
import io.netty.handler.codec.dns.DnsSection;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

/**
 * Local UDP DNS server whose answer depends on the first label of the queried name:
 * {@code dual} has an A record and no AAAA record, {@code both} has an A and an AAAA record,
 * {@code txt} has a TXT record, {@code missing} is NXDOMAIN,
 * {@code broken} is SERVFAIL, {@code refused} is REFUSED and {@code silent} never answers.
 * {@code truncated} is an empty truncated answer and {@code slow} is an empty answer after 200 ms.
 * {@code alias} and {@code refusedalias} are answered with only a CNAME to {@code dual} and {@code refused}.
 * {@code referral} is answered with only the name server of a delegated zone.
 * {@code flaky} answers REFUSED once and then never answers, {@code recovering} answers REFUSED once and then has an
 * A record.
 */
public class FakeDnsServer implements AutoCloseable {
    private final NioEventLoopGroup group = new NioEventLoopGroup(1);
    private final Channel channel;

    public FakeDnsServer() throws InterruptedException {
        channel = new Bootstrap()
                .group(group)
                .channel(NioDatagramChannel.class)
                .handler(new ChannelInitializer<NioDatagramChannel>() {
                    @Override
                    protected void initChannel(NioDatagramChannel ch) {
                        ch.pipeline().addLast(new DatagramDnsQueryDecoder(), new DatagramDnsResponseEncoder(), new Handler());
                    }
                })
                .bind("127.0.0.1", 0).sync().channel();
    }

    public String address() {
        return "127.0.0.1:" + ((InetSocketAddress) channel.localAddress()).getPort();
    }

    @Override
    public void close() {
        channel.close().syncUninterruptibly();
        group.shutdownGracefully(0, 1, TimeUnit.SECONDS).syncUninterruptibly();
    }

    private static class Handler extends SimpleChannelInboundHandler<DatagramDnsQuery> {
        private final Set<String> answeredOnce = ConcurrentHashMap.newKeySet();

        @Override
        protected void channelRead0(ChannelHandlerContext ctx, DatagramDnsQuery query) {
            final DnsQuestion question = query.recordAt(DnsSection.QUESTION);
            final String host = question.name().substring(0, question.name().indexOf('.'));
            final boolean firstQuery = answeredOnce.add(question.name() + question.type());
            if (host.equals("silent") || (host.equals("flaky") && !firstQuery)) {
                return;
            }

            final DnsResponseCode code = switch (host) {
                case "missing" -> DnsResponseCode.NXDOMAIN;
                case "broken" -> DnsResponseCode.SERVFAIL;
                case "refused" -> DnsResponseCode.REFUSED;
                case "flaky", "recovering" -> firstQuery ? DnsResponseCode.REFUSED : DnsResponseCode.NOERROR;
                default -> DnsResponseCode.NOERROR;
            };
            final DatagramDnsResponse response = new DatagramDnsResponse(query.recipient(), query.sender(), query.id(), DnsOpCode.QUERY, code);
            response.setAuthoritativeAnswer(true);
            response.setTruncated(host.equals("truncated"));
            response.addRecord(DnsSection.QUESTION, question);

            if ((host.equals("dual") || host.equals("both") || (host.equals("recovering") && !firstQuery)) && question.type() == DnsRecordType.A) {
                response.addRecord(DnsSection.ANSWER, new DefaultDnsRawRecord(question.name(), DnsRecordType.A, 60,
                        Unpooled.wrappedBuffer(new byte[]{10, 0, 0, 1})));
            } else if (host.equals("both") && question.type() == DnsRecordType.AAAA) {
                response.addRecord(DnsSection.ANSWER, new DefaultDnsRawRecord(question.name(), DnsRecordType.AAAA, 120,
                        Unpooled.wrappedBuffer(new byte[]{0x20, 0x01, 0x0d, (byte) 0xb8, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1})));
            } else if (host.equals("txt") && question.type() == DnsRecordType.TXT) {
                final byte[] text = "graylog".getBytes(StandardCharsets.US_ASCII);
                response.addRecord(DnsSection.ANSWER, new DefaultDnsRawRecord(question.name(), DnsRecordType.TXT, 300,
                        Unpooled.buffer().writeByte(text.length).writeBytes(text)));
            } else if (host.equals("alias") || host.equals("refusedalias")) {
                response.addRecord(DnsSection.ANSWER, new DefaultDnsRawRecord(question.name(), DnsRecordType.CNAME, 60,
                        encodeName(host.equals("alias") ? "dual.graylog.test" : "refused.graylog.test")));
            } else if (host.equals("referral")) {
                response.addRecord(DnsSection.AUTHORITY, new DefaultDnsRawRecord(question.name(), DnsRecordType.NS, 60,
                        encodeName("refused.graylog.test")));
            }
            ctx.executor().schedule(() -> ctx.writeAndFlush(response), host.equals("slow") ? 200 : 0, TimeUnit.MILLISECONDS);
        }

        private static ByteBuf encodeName(String name) {
            final ByteBuf buffer = Unpooled.buffer();
            for (final String label : name.split("\\.")) {
                buffer.writeByte(label.length()).writeBytes(label.getBytes(StandardCharsets.US_ASCII));
            }
            return buffer.writeByte(0);
        }
    }
}
