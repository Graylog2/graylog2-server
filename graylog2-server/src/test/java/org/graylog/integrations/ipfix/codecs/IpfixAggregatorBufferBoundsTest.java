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
package org.graylog.integrations.ipfix.codecs;

import com.google.common.base.Ticker;
import com.google.common.cache.Cache;
import com.google.common.util.concurrent.ThreadFactoryBuilder;
import com.google.protobuf.ByteString;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.Unpooled;
import org.graylog.integrations.ipfix.IpfixJournal;
import org.graylog2.plugin.inputs.codecs.CodecAggregator;
import org.graylog2.shared.SuppressForbidden;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.net.InetSocketAddress;
import java.nio.ByteBuffer;
import java.util.ArrayList;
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
 * Checks the bounds of the buffer that holds IPFIX data sets until their templates arrive.
 */
class IpfixAggregatorBufferBoundsTest {
    private static final int IPFIX_HEADER_LENGTH = 16;
    private static final int SET_HEADER_LENGTH = 4;
    private static final int FIRST_TEMPLATE_ID = 256;
    private static final int MTU_PAYLOAD = 1472;
    private static final int MAX_UDP_PAYLOAD = 65507;

    private final InetSocketAddress sender = new InetSocketAddress("192.0.2.20", 4739);

    /**
     * Builds an IPFIX message of {@code payloadSize} bytes with {@code emptySets} data sets with distinct IDs.
     */
    private static byte[] buildMessage(int payloadSize, int emptySets) {
        final int setSpace = payloadSize - IPFIX_HEADER_LENGTH;
        if (emptySets * SET_HEADER_LENGTH > setSpace) {
            throw new IllegalArgumentException("Too many sets for payload size");
        }
        int remaining = setSpace - emptySets * SET_HEADER_LENGTH;
        int length = payloadSize;
        if (remaining > 0 && remaining < SET_HEADER_LENGTH) {
            length -= remaining;
            remaining = 0;
        }
        final ByteBuffer bb = ByteBuffer.allocate(length);
        writeHeader(bb, length);
        for (int i = 0; i < emptySets; i++) {
            bb.putShort((short) (FIRST_TEMPLATE_ID + i));
            bb.putShort((short) SET_HEADER_LENGTH);
        }
        if (remaining > 0) {
            bb.putShort((short) FIRST_TEMPLATE_ID);
            bb.putShort((short) remaining);
        }
        return bb.array();
    }

    /**
     * A message with one data set for template 256 holding one IPv4 source address record, which is
     * {@code address} so that data sets can be told apart.
     */
    private static byte[] dataMessage(int address) {
        final int length = IPFIX_HEADER_LENGTH + 8;
        final ByteBuffer bb = ByteBuffer.allocate(length);
        writeHeader(bb, length);
        bb.putShort((short) FIRST_TEMPLATE_ID);
        bb.putShort((short) 8);
        bb.putInt(address);
        return bb.array();
    }

    private static ByteString record(int address) {
        return ByteString.copyFrom(ByteBuffer.allocate(4).putInt(address).array());
    }

    /**
     * A message with {@code count} templates with distinct IDs from {@code firstId}, each with {@code fieldCount} fields.
     */
    private static byte[] templatesMessage(int firstId, int count, int fieldCount) {
        final int recordLength = 4 + 4 * fieldCount;
        final int length = IPFIX_HEADER_LENGTH + SET_HEADER_LENGTH + count * recordLength;
        final ByteBuffer bb = ByteBuffer.allocate(length);
        writeHeader(bb, length);
        bb.putShort((short) 2);
        bb.putShort((short) (SET_HEADER_LENGTH + count * recordLength));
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
     * A message with the template for {@link #dataMessage(int)}: template 256 with one sourceIPv4Address field.
     */
    private static byte[] templateMessage() {
        final int length = IPFIX_HEADER_LENGTH + 12;
        final ByteBuffer bb = ByteBuffer.allocate(length);
        writeHeader(bb, length);
        bb.putShort((short) 2);                  // template set
        bb.putShort((short) 12);                 // set length
        bb.putShort((short) FIRST_TEMPLATE_ID);  // template id
        bb.putShort((short) 1);                  // field count
        bb.putShort((short) 8);                  // sourceIPv4Address
        bb.putShort((short) 4);                  // field length
        return bb.array();
    }

    private static void writeHeader(ByteBuffer bb, int length) {
        bb.putShort((short) 10);                   // version
        bb.putShort((short) length);               // message length
        bb.putInt(1_700_000_000);                  // export time
        bb.putInt(1);                              // sequence
        bb.putInt(42);                             // observation domain id
    }

    private static CodecAggregator.Result add(IpfixAggregator aggregator, byte[] message, InetSocketAddress remoteAddress) {
        final ByteBuf buf = Unpooled.wrappedBuffer(message);
        return aggregator.addChunk(buf, remoteAddress);
    }

    @SuppressForbidden("Reads the private buffer state of the aggregator")
    private static Cache<?, ?> packetCache(IpfixAggregator aggregator) throws Exception {
        final Field field = IpfixAggregator.class.getDeclaredField("packetCache");
        field.setAccessible(true);
        final Cache<?, ?> cache = (Cache<?, ?>) field.get(aggregator);
        cache.cleanUp(); // runs pending expiry, which updates the buffered bytes
        return cache;
    }

    @SuppressForbidden("Reads the private buffer state of the aggregator")
    private static long bufferedBytes(IpfixAggregator aggregator) throws Exception {
        packetCache(aggregator);
        final Field field = IpfixAggregator.class.getDeclaredField("bufferedBytes");
        field.setAccessible(true);
        return field.getLong(aggregator);
    }

    private static long bufferedExporters(IpfixAggregator aggregator) throws Exception {
        return packetCache(aggregator).size();
    }

    @SuppressForbidden("Reads the private buffer state of the aggregator")
    private static long bufferedDataSets(IpfixAggregator aggregator) throws Exception {
        long count = 0;
        for (Object bufferedDataSets : packetCache(aggregator).asMap().values()) {
            final Field field = bufferedDataSets.getClass().getDeclaredField("dataSets");
            field.setAccessible(true);
            count += ((List<?>) field.get(bufferedDataSets)).size();
        }
        return count;
    }

    @SuppressForbidden("Reads the private template cache of the aggregator")
    private static long cachedTemplates(IpfixAggregator aggregator) throws Exception {
        final Field field = IpfixAggregator.class.getDeclaredField("templateCache");
        field.setAccessible(true);
        final Cache<?, ?> cache = (Cache<?, ?>) field.get(aggregator);
        cache.cleanUp();
        return cache.size();
    }

    private static List<ByteString> releasedRecords(CodecAggregator.Result result) throws Exception {
        if (result.getMessage() == null) {
            return List.of();
        }
        return IpfixJournal.RawIpfix.parseFrom(ByteBufUtil.getBytes(result.getMessage())).getDataSetsList().stream()
                .map(IpfixJournal.DataSet::getDataRecords)
                .toList();
    }

    private static InetSocketAddress exporter(int i) {
        return new InetSocketAddress(f("10.%d.%d.%d", (i >> 16) & 0xff, (i >> 8) & 0xff, i & 0xff), 4739);
    }

    @Test
    void dataSetsWithManyUnknownTemplateIdsAreBufferedTogether() throws Exception {
        final int sets = IpfixAggregator.MAX_TEMPLATE_IDS_PER_MESSAGE;
        final byte[] message = buildMessage(MTU_PAYLOAD, sets);
        final IpfixAggregator aggregator = new IpfixAggregator();

        final CodecAggregator.Result result = add(aggregator, message, sender);

        assertThat(result.isValid()).isTrue();
        assertThat(result.getMessage()).isNull();
        assertThat(bufferedExporters(aggregator)).isEqualTo(1);
        // the buffer holds the data sets of the message and their size
        final int distinctDataSets = sets + 1; // the padding set reuses an ID but has different content
        assertThat(bufferedDataSets(aggregator)).isEqualTo(distinctDataSets);
        final long paddingContent = MTU_PAYLOAD - IPFIX_HEADER_LENGTH - (long) (sets + 1) * SET_HEADER_LENGTH;
        assertThat(bufferedBytes(aggregator)).isEqualTo(distinctDataSets * 128L + paddingContent);
    }

    @Test
    void messageOverTemplateIdLimitIsDropped() throws Exception {
        final byte[] message = buildMessage(MTU_PAYLOAD, IpfixAggregator.MAX_TEMPLATE_IDS_PER_MESSAGE + 1);
        final IpfixAggregator aggregator = new IpfixAggregator();

        final CodecAggregator.Result result = add(aggregator, message, sender);

        assertThat(result.isValid()).isFalse();
        assertThat(result.getMessage()).isNull();
        assertThat(bufferedExporters(aggregator)).isZero();
        assertThat(bufferedBytes(aggregator)).isZero();
    }

    @Test
    void perExporterLimitHolds() throws Exception {
        final IpfixAggregator aggregator = new IpfixAggregator();

        int dropped = 0;
        for (int i = 0; i < 40; i++) {
            // vary the content so the data sets are distinct
            final byte[] message = buildMessage(MAX_UDP_PAYLOAD, 1);
            message[message.length - 1] = (byte) i;
            if (!add(aggregator, message, sender).isValid()) {
                dropped++;
            }
        }

        assertThat(dropped).isPositive();
        assertThat(bufferedBytes(aggregator)).isLessThanOrEqualTo(IpfixAggregator.MAX_BUFFERED_BYTES_PER_EXPORTER);
    }

    @Test
    void globalLimitHoldsAcrossManyExporterAddresses() throws Exception {
        final byte[] message = buildMessage(MAX_UDP_PAYLOAD, 1);
        final IpfixAggregator aggregator = new IpfixAggregator();

        int dropped = 0;
        for (int i = 0; i < 2000; i++) {
            if (!add(aggregator, message, exporter(i)).isValid()) {
                dropped++;
            }
            assertThat(bufferedBytes(aggregator)).isLessThanOrEqualTo(IpfixAggregator.MAX_BUFFERED_BYTES);
        }

        assertThat(dropped).isPositive();
        assertThat(bufferedBytes(aggregator)).isGreaterThan(IpfixAggregator.MAX_BUFFERED_BYTES - MAX_UDP_PAYLOAD - 1024);
    }

    @Test
    void bufferedDataSetsAreReleasedWhenTemplateArrives() throws Exception {
        final IpfixAggregator aggregator = new IpfixAggregator();

        for (int i = 1; i <= 3; i++) {
            final CodecAggregator.Result buffered = add(aggregator, dataMessage(i), sender);
            assertThat(buffered.isValid()).isTrue();
            assertThat(buffered.getMessage()).isNull();
        }
        assertThat(bufferedDataSets(aggregator)).isEqualTo(3);

        final CodecAggregator.Result released = add(aggregator, templateMessage(), sender);
        assertThat(released.isValid()).isTrue();
        assertThat(IpfixJournal.RawIpfix.parseFrom(ByteBufUtil.getBytes(released.getMessage())).getTemplatesMap())
                .containsKey(FIRST_TEMPLATE_ID);
        assertThat(releasedRecords(released)).containsExactlyInAnyOrder(record(1), record(2), record(3));
        assertThat(bufferedExporters(aggregator)).isZero();
        assertThat(bufferedBytes(aggregator)).isZero();
    }

    @Test
    void templateCacheIsBoundedByEntriesAndBytes() throws Exception {
        final IpfixAggregator aggregator = new IpfixAggregator();

        // 8000 minimal templates (4 bytes each) still leave at most 5000 entries
        add(aggregator, templatesMessage(FIRST_TEMPLATE_ID, 4000, 0), sender);
        add(aggregator, templatesMessage(FIRST_TEMPLATE_ID + 4000, 4000, 0), sender);
        assertThat(cachedTemplates(aggregator)).isPositive().isLessThanOrEqualTo(5000);

        // 400 templates of about 64 KB each (25 MB) are bounded by bytes
        final IpfixAggregator largeTemplates = new IpfixAggregator();
        final int fieldCount = 16000;
        for (int i = 0; i < 400; i++) {
            add(largeTemplates, templatesMessage(FIRST_TEMPLATE_ID + i, 1, fieldCount), sender);
        }
        assertThat(cachedTemplates(largeTemplates)).isPositive()
                .isLessThanOrEqualTo(IpfixAggregator.MAX_TEMPLATE_CACHE_BYTES / (4 + 4L * fieldCount));
    }

    @Test
    void expiryReleasesBufferedBytes() throws Exception {
        final AtomicLong nanos = new AtomicLong();
        final IpfixAggregator aggregator = new IpfixAggregator(new Ticker() {
            @Override
            public long read() {
                return nanos.get();
            }
        });

        for (int i = 0; i < 100; i++) {
            add(aggregator, buildMessage(MTU_PAYLOAD, 10), exporter(i));
        }
        assertThat(bufferedBytes(aggregator)).isPositive();

        nanos.addAndGet(TimeUnit.MINUTES.toNanos(2));

        assertThat(bufferedBytes(aggregator)).isZero();
        assertThat(bufferedExporters(aggregator)).isZero();
    }

    @Test
    void concurrentBufferingAndReleaseKeepsAccountingConsistent() throws Exception {
        final IpfixAggregator aggregator = new IpfixAggregator();
        final int threads = 8;
        final int exporters = 20;
        final int rounds = 20;
        final Queue<ByteString> emitted = new ConcurrentLinkedQueue<>();
        final ExecutorService executor = Executors.newFixedThreadPool(threads,
                new ThreadFactoryBuilder().setNameFormat("ipfix-buffer-test-%d").build());
        try {
            final List<Future<?>> futures = new ArrayList<>();
            for (int t = 0; t < threads; t++) {
                final int thread = t;
                futures.add(executor.submit(() -> {
                    // all threads buffer for the same exporters, and each thread releases some of them midway
                    for (int round = 0; round < rounds; round++) {
                        for (int e = 0; e < exporters; e++) {
                            emitted.addAll(releasedRecords(add(aggregator, dataMessage((thread * rounds + round) * exporters + e), exporter(e))));
                            if (round == rounds / 2 && e % threads == thread) {
                                emitted.addAll(releasedRecords(add(aggregator, templateMessage(), exporter(e))));
                            }
                        }
                    }
                    return null;
                }));
            }
            for (Future<?> future : futures) {
                future.get(1, TimeUnit.MINUTES);
            }
            assertThat(bufferedBytes(aggregator)).isLessThanOrEqualTo(IpfixAggregator.MAX_BUFFERED_BYTES);

            for (int e = 0; e < exporters; e++) {
                emitted.addAll(releasedRecords(add(aggregator, templateMessage(), exporter(e))));
            }
            assertThat(bufferedDataSets(aggregator)).isZero();
            assertThat(bufferedBytes(aggregator)).isZero();
            // every data set came out exactly once, either directly or released from the buffer
            assertThat(emitted).hasSize(threads * rounds * exporters).doesNotHaveDuplicates();
        } finally {
            executor.shutdownNow();
        }
    }
}
