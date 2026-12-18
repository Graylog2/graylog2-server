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
package org.graylog.plugins.netflow.codecs;

import com.google.common.base.Ticker;
import com.google.common.cache.Cache;
import com.google.common.util.concurrent.ThreadFactoryBuilder;
import com.google.protobuf.ByteString;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.Unpooled;
import org.graylog.plugins.netflow.v9.NetFlowV9Journal;
import org.graylog2.plugin.inputs.codecs.CodecAggregator;
import org.graylog2.shared.SuppressForbidden;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.net.InetSocketAddress;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;
import static org.graylog2.shared.utilities.StringUtils.f;

/**
 * Checks the bounds of the buffer that holds NetFlow v9 packets until their templates arrive.
 */
class NetflowV9CodecAggregatorBufferBoundsTest {
    private static final int V9_HEADER_LENGTH = 20;
    private static final int FLOWSET_HEADER_LENGTH = 4;
    private static final int FIRST_TEMPLATE_ID = 256;
    // UDP payload on a 1500 byte MTU
    private static final int MTU_PAYLOAD = 1472;
    // largest UDP payload over IPv4
    private static final int MAX_UDP_PAYLOAD = 65507;

    private final InetSocketAddress sender = new InetSocketAddress("192.0.2.10", 2055);

    /**
     * Builds a v9 packet of {@code payloadSize} bytes with {@code distinctIds} data flowsets with distinct IDs.
     */
    private static byte[] buildPacket(int payloadSize, int distinctIds) {
        if (distinctIds * FLOWSET_HEADER_LENGTH > payloadSize - V9_HEADER_LENGTH) {
            throw new IllegalArgumentException("Too many IDs for payload size");
        }
        final ByteBuffer bb = ByteBuffer.allocate(payloadSize);
        writeHeader(bb, distinctIds);
        for (int i = 0; i < distinctIds; i++) {
            bb.putShort((short) (FIRST_TEMPLATE_ID + i));
            bb.putShort((short) FLOWSET_HEADER_LENGTH);
        }
        final int remaining = bb.remaining();
        if (remaining >= FLOWSET_HEADER_LENGTH) {
            bb.putShort((short) FIRST_TEMPLATE_ID);
            bb.putShort((short) remaining);
        } else if (remaining > 0) {
            final byte[] out = new byte[payloadSize - remaining];
            System.arraycopy(bb.array(), 0, out, 0, out.length);
            return out;
        }
        return bb.array();
    }

    /**
     * A packet with one data flowset for template 256 holding one IPv4 source address record, which is
     * {@code address} so that packets can be told apart.
     */
    private static byte[] dataPacket(int address) {
        final ByteBuffer bb = ByteBuffer.allocate(V9_HEADER_LENGTH + 8);
        writeHeader(bb, 1);
        bb.putShort((short) FIRST_TEMPLATE_ID);
        bb.putShort((short) 8);
        bb.putInt(address);
        return bb.array();
    }

    /**
     * A packet with {@code count} templates with distinct IDs, each with {@code fieldCount} fields.
     */
    private static byte[] templatesPacket(int firstId, int count, int fieldCount) {
        final int recordLength = 4 + 4 * fieldCount;
        final ByteBuffer bb = ByteBuffer.allocate(V9_HEADER_LENGTH + FLOWSET_HEADER_LENGTH + count * recordLength);
        writeHeader(bb, count);
        bb.putShort((short) 0);
        bb.putShort((short) (FLOWSET_HEADER_LENGTH + count * recordLength));
        for (int i = 0; i < count; i++) {
            bb.putShort((short) (firstId + i));
            bb.putShort((short) fieldCount);
            for (int field = 0; field < fieldCount; field++) {
                bb.putShort((short) 8);
                bb.putShort((short) 4);
            }
        }
        return bb.array();
    }

    /**
     * A packet with the template for {@link #dataPacket(int)}: template 256 with one IPV4_SRC_ADDR field.
     */
    private static byte[] templatePacket() {
        final ByteBuffer bb = ByteBuffer.allocate(V9_HEADER_LENGTH + 12);
        writeHeader(bb, 1);
        bb.putShort((short) 0);                  // template flowset
        bb.putShort((short) 12);                 // flowset length
        bb.putShort((short) FIRST_TEMPLATE_ID);  // template id
        bb.putShort((short) 1);                  // field count
        bb.putShort((short) 8);                  // IPV4_SRC_ADDR
        bb.putShort((short) 4);                  // field length
        return bb.array();
    }

    private static void writeHeader(ByteBuffer bb, int count) {
        bb.putShort((short) 9);                    // version
        bb.putShort((short) count);                // count
        bb.putInt(12345);                          // sysUptime
        bb.putInt(1_700_000_000);                  // unixSecs
        bb.putInt(1);                              // sequence
        bb.putInt(42);                             // sourceId
    }

    private static CodecAggregator.Result add(NetflowV9CodecAggregator aggregator, byte[] packet, InetSocketAddress remoteAddress) {
        final ByteBuf buf = Unpooled.wrappedBuffer(packet);
        return aggregator.addChunk(buf, remoteAddress);
    }

    @SuppressForbidden("Reads the private buffer state of the aggregator")
    private static Cache<?, ?> packetCache(NetflowV9CodecAggregator aggregator) throws Exception {
        final Field field = NetflowV9CodecAggregator.class.getDeclaredField("packetCache");
        field.setAccessible(true);
        final Cache<?, ?> cache = (Cache<?, ?>) field.get(aggregator);
        cache.cleanUp(); // runs pending expiry, which updates the buffered bytes
        return cache;
    }

    @SuppressForbidden("Reads the private buffer state of the aggregator")
    private static long bufferedBytes(NetflowV9CodecAggregator aggregator) throws Exception {
        packetCache(aggregator);
        final Field field = NetflowV9CodecAggregator.class.getDeclaredField("bufferedBytes");
        field.setAccessible(true);
        return field.getLong(aggregator);
    }

    private static long bufferedExporters(NetflowV9CodecAggregator aggregator) throws Exception {
        return packetCache(aggregator).size();
    }

    @SuppressForbidden("Reads the private buffer state of the aggregator")
    private static long bufferedPackets(NetflowV9CodecAggregator aggregator) throws Exception {
        long count = 0;
        for (Object bufferedPackets : packetCache(aggregator).asMap().values()) {
            final Field field = bufferedPackets.getClass().getDeclaredField("packets");
            field.setAccessible(true);
            count += ((List<?>) field.get(bufferedPackets)).size();
        }
        return count;
    }

    @SuppressForbidden("Reads the private template cache of the aggregator")
    private static long cachedTemplates(NetflowV9CodecAggregator aggregator) throws Exception {
        final Field field = NetflowV9CodecAggregator.class.getDeclaredField("templateCache");
        field.setAccessible(true);
        final Cache<?, ?> cache = (Cache<?, ?>) field.get(aggregator);
        cache.cleanUp();
        return cache.size();
    }

    private static NetFlowV9Journal.RawNetflowV9 journalMessage(CodecAggregator.Result result) throws Exception {
        final byte[] bytes = ByteBufUtil.getBytes(result.getMessage());
        assertThat(bytes[0]).isEqualTo(NetFlowCodec.ORDERED_V9_MARKER);
        return NetFlowV9Journal.RawNetflowV9.parseFrom(Arrays.copyOfRange(bytes, 1, bytes.length));
    }

    private static InetSocketAddress exporter(int i) {
        return new InetSocketAddress(f("10.%d.%d.%d", (i >> 16) & 0xff, (i >> 8) & 0xff, i & 0xff), 2055);
    }

    @Test
    void packetWithManyUnknownTemplateIdsIsBufferedAsOneEntry() throws Exception {
        final int ids = NetflowV9CodecAggregator.MAX_TEMPLATE_IDS_PER_PACKET;
        final byte[] packet = buildPacket(MTU_PAYLOAD, ids);
        final NetflowV9CodecAggregator aggregator = new NetflowV9CodecAggregator();

        final CodecAggregator.Result result = add(aggregator, packet, sender);

        assertThat(result.isValid()).isTrue();
        assertThat(result.getMessage()).isNull();
        assertThat(bufferedExporters(aggregator)).isEqualTo(1);
        assertThat(bufferedPackets(aggregator)).isEqualTo(1);
        // payload plus overhead
        assertThat(bufferedBytes(aggregator)).isEqualTo(MTU_PAYLOAD + 128L + ids * 48L);
    }

    @Test
    void packetOverTemplateIdLimitIsDropped() throws Exception {
        final byte[] packet = buildPacket(MTU_PAYLOAD, NetflowV9CodecAggregator.MAX_TEMPLATE_IDS_PER_PACKET + 1);
        final NetflowV9CodecAggregator aggregator = new NetflowV9CodecAggregator();

        final CodecAggregator.Result result = add(aggregator, packet, sender);

        assertThat(result.isValid()).isFalse();
        assertThat(result.getMessage()).isNull();
        assertThat(bufferedExporters(aggregator)).isZero();
        assertThat(bufferedBytes(aggregator)).isZero();
    }

    @Test
    void perExporterLimitHolds() throws Exception {
        final byte[] packet = buildPacket(MAX_UDP_PAYLOAD, 1);
        final NetflowV9CodecAggregator aggregator = new NetflowV9CodecAggregator();

        int dropped = 0;
        for (int i = 0; i < 40; i++) {
            if (!add(aggregator, packet, sender).isValid()) {
                dropped++;
            }
        }

        assertThat(dropped).isPositive();
        assertThat(bufferedBytes(aggregator)).isLessThanOrEqualTo(NetflowV9CodecAggregator.MAX_BUFFERED_BYTES_PER_EXPORTER);
    }

    @Test
    void globalLimitHoldsAcrossManyExporterAddresses() throws Exception {
        final byte[] packet = buildPacket(MAX_UDP_PAYLOAD, 1);
        final NetflowV9CodecAggregator aggregator = new NetflowV9CodecAggregator();

        int dropped = 0;
        for (int i = 0; i < 2000; i++) {
            if (!add(aggregator, packet, exporter(i)).isValid()) {
                dropped++;
            }
            assertThat(bufferedBytes(aggregator)).isLessThanOrEqualTo(NetflowV9CodecAggregator.MAX_BUFFERED_BYTES);
        }

        assertThat(dropped).isPositive();
        assertThat(bufferedBytes(aggregator)).isGreaterThan(NetflowV9CodecAggregator.MAX_BUFFERED_BYTES - MAX_UDP_PAYLOAD - 1024);
    }

    @Test
    void bufferedPacketsAreReleasedWhenTemplateArrives() throws Exception {
        final NetflowV9CodecAggregator aggregator = new NetflowV9CodecAggregator();

        for (int i = 1; i <= 3; i++) {
            final CodecAggregator.Result buffered = add(aggregator, dataPacket(i), sender);
            assertThat(buffered.isValid()).isTrue();
            assertThat(buffered.getMessage()).isNull();
        }
        assertThat(bufferedPackets(aggregator)).isEqualTo(3);

        final CodecAggregator.Result released = add(aggregator, templatePacket(), sender);
        assertThat(released.isValid()).isTrue();
        final NetFlowV9Journal.RawNetflowV9 journal = journalMessage(released);
        assertThat(journal.getTemplatesMap()).containsKey(FIRST_TEMPLATE_ID);
        assertThat(journal.getPacketsList()).contains(
                ByteString.copyFrom(dataPacket(1)), ByteString.copyFrom(dataPacket(2)), ByteString.copyFrom(dataPacket(3)));
        assertThat(bufferedExporters(aggregator)).isZero();
        assertThat(bufferedBytes(aggregator)).isZero();
    }

    @Test
    void templateCacheIsBoundedByEntriesAndBytes() throws Exception {
        final NetflowV9CodecAggregator aggregator = new NetflowV9CodecAggregator();

        // 8000 minimal templates (4 bytes each) still leave at most 5000 entries
        add(aggregator, templatesPacket(FIRST_TEMPLATE_ID, 4000, 0), sender);
        add(aggregator, templatesPacket(FIRST_TEMPLATE_ID + 4000, 4000, 0), sender);
        assertThat(cachedTemplates(aggregator)).isPositive().isLessThanOrEqualTo(5000);

        // 400 templates of about 64 KB each (25 MB) are bounded by bytes
        final NetflowV9CodecAggregator largeTemplates = new NetflowV9CodecAggregator();
        final int fieldCount = 16000;
        for (int i = 0; i < 400; i++) {
            add(largeTemplates, templatesPacket(FIRST_TEMPLATE_ID + i, 1, fieldCount), sender);
        }
        assertThat(cachedTemplates(largeTemplates)).isPositive()
                .isLessThanOrEqualTo(NetflowV9CodecAggregator.MAX_TEMPLATE_CACHE_BYTES / (4 + 4L * fieldCount));
    }

    @Test
    void expiryReleasesBufferedBytes() throws Exception {
        final AtomicLong nanos = new AtomicLong();
        final NetflowV9CodecAggregator aggregator = new NetflowV9CodecAggregator(new Ticker() {
            @Override
            public long read() {
                return nanos.get();
            }
        });

        for (int i = 0; i < 100; i++) {
            add(aggregator, buildPacket(MTU_PAYLOAD, 10), exporter(i));
        }
        assertThat(bufferedBytes(aggregator)).isPositive();

        nanos.addAndGet(TimeUnit.MINUTES.toNanos(2));

        assertThat(bufferedBytes(aggregator)).isZero();
        assertThat(bufferedExporters(aggregator)).isZero();
    }

    @Test
    void concurrentBufferingAndReleaseKeepsAccountingConsistent() throws Exception {
        final NetflowV9CodecAggregator aggregator = new NetflowV9CodecAggregator();
        final int threads = 8;
        final int exporters = 20;
        final int rounds = 20;
        final Queue<ByteString> emitted = new ConcurrentLinkedQueue<>();
        final ExecutorService executor = Executors.newFixedThreadPool(threads,
                new ThreadFactoryBuilder().setNameFormat("netflow-buffer-test-%d").build());
        try {
            final List<Future<?>> futures = new ArrayList<>();
            for (int t = 0; t < threads; t++) {
                final int thread = t;
                futures.add(executor.submit(() -> {
                    // all threads buffer for the same exporters, and each thread releases some of them midway
                    for (int round = 0; round < rounds; round++) {
                        for (int e = 0; e < exporters; e++) {
                            collect(add(aggregator, dataPacket((thread * rounds + round) * exporters + e), exporter(e)), emitted);
                            if (round == rounds / 2 && e % threads == thread) {
                                collect(add(aggregator, templatePacket(), exporter(e)), emitted);
                            }
                        }
                    }
                    return null;
                }));
            }
            for (Future<?> future : futures) {
                future.get(1, TimeUnit.MINUTES);
            }
            assertThat(bufferedBytes(aggregator)).isLessThanOrEqualTo(NetflowV9CodecAggregator.MAX_BUFFERED_BYTES);

            for (int e = 0; e < exporters; e++) {
                collect(add(aggregator, templatePacket(), exporter(e)), emitted);
            }
            assertThat(bufferedPackets(aggregator)).isZero();
            assertThat(bufferedBytes(aggregator)).isZero();
            // every data packet came out exactly once, either directly or released from the buffer
            final ByteString template = ByteString.copyFrom(templatePacket());
            final List<ByteString> dataPackets = emitted.stream().filter(packet -> !packet.equals(template)).toList();
            assertThat(dataPackets).hasSize(threads * rounds * exporters).doesNotHaveDuplicates();
        } finally {
            executor.shutdownNow();
        }
    }

    private static void collect(CodecAggregator.Result result, Queue<ByteString> emitted) throws Exception {
        if (result.getMessage() != null) {
            emitted.addAll(journalMessage(result).getPacketsList());
        }
    }
}
