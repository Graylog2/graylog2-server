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

import com.github.joschi.jadconfig.util.Size;
import com.google.common.annotations.VisibleForTesting;
import com.google.common.base.Ticker;
import com.google.common.cache.Cache;
import com.google.common.cache.CacheBuilder;
import com.google.common.cache.RemovalListener;
import com.google.protobuf.ByteString;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import org.graylog.integrations.ipfix.InformationElementDefinitions;
import org.graylog.integrations.ipfix.IpfixJournal;
import org.graylog.integrations.ipfix.IpfixParser;
import org.graylog.integrations.ipfix.ShallowDataSet;
import org.graylog.integrations.ipfix.ShallowOptionsTemplateSet;
import org.graylog.integrations.ipfix.ShallowTemplateSet;
import org.graylog.plugins.netflow.codecs.RemoteAddressCodecAggregator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.net.SocketAddress;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

public class IpfixAggregator implements RemoteAddressCodecAggregator {
    private static final Logger LOG = LoggerFactory.getLogger(IpfixAggregator.class);
    // Maximum distinct template IDs per message.
    @VisibleForTesting
    static final int MAX_TEMPLATE_IDS_PER_MESSAGE = 128;
    // Limit for all exporters of this input.
    @VisibleForTesting
    static final long MAX_BUFFERED_BYTES = Size.megabytes(16).toBytes();
    // Limit for a single exporter.
    @VisibleForTesting
    static final long MAX_BUFFERED_BYTES_PER_EXPORTER = Size.megabytes(1).toBytes();
    @VisibleForTesting
    static final long MAX_TEMPLATE_CACHE_BYTES = Size.megabytes(16).toBytes();
    // Minimum template weight, limits the cache to 5000 entries.
    private static final int TEMPLATE_ENTRY_WEIGHT = (int) (MAX_TEMPLATE_CACHE_BYTES / 5000);
    // Estimated overhead per entry.
    private static final int ENTRY_OVERHEAD_BYTES = 128;

    private final Cache<TemplateKey, ShallowTemplateSet.Record> templateCache;
    private final Cache<TemplateKey, ShallowOptionsTemplateSet.Record> optionsTemplateCache;
    // Guarded by bufferLock, including the removal listener.
    private final Cache<TemplateKey, BufferedDataSets> packetCache;
    private final Object bufferLock = new Object();
    private long bufferedBytes = 0; // guarded by bufferLock
    private final IpfixParser shallowParser = new IpfixParser(InformationElementDefinitions.empty());

    public IpfixAggregator() {
        this(Ticker.systemTicker());
    }

    @VisibleForTesting
    IpfixAggregator(Ticker ticker) {
        this.templateCache = CacheBuilder.newBuilder()
                                         .maximumWeight(MAX_TEMPLATE_CACHE_BYTES)
                                         .weigher((TemplateKey key, ShallowTemplateSet.Record value) -> Math.max(value.getRecordBytes().length, TEMPLATE_ENTRY_WEIGHT))
                                         .removalListener(notification -> LOG.debug("Removed [{}] from template cache for reason [{}]", notification.getKey(), notification.getCause()))
                                         .recordStats()
                                         .build();
        this.optionsTemplateCache = CacheBuilder.newBuilder()
                                                .maximumWeight(MAX_TEMPLATE_CACHE_BYTES)
                                                .weigher((TemplateKey key, ShallowOptionsTemplateSet.Record value) -> Math.max(value.getRecordBytes().length, TEMPLATE_ENTRY_WEIGHT))
                                                .removalListener(notification -> LOG.debug("Removed [{}] from options template cache for reason [{}]", notification.getKey(), notification.getCause()))
                                                .build();
        this.packetCache = CacheBuilder.newBuilder()
                                       .expireAfterWrite(1, TimeUnit.MINUTES)
                                       .ticker(ticker)
                                       .removalListener((RemovalListener<TemplateKey, BufferedDataSets>) notification -> {
                                           LOG.debug("Removed [{}] from packet cache for reason [{}]", notification.getKey(), notification.getCause());
                                           final BufferedDataSets removed = notification.getValue();
                                           if (removed != null) {
                                               bufferedBytes -= removed.clear();
                                           }
                                       })
                                       .recordStats()
                                       .build();
    }

    @Nonnull
    @Override
    public Result addChunk(ByteBuf buf, @Nullable SocketAddress remoteAddress) {
        if (!buf.isReadable(2)) {
            return new Result(null, false);
        }
        try {
            final IpfixParser.MessageDescription messageDescription = shallowParser.shallowParseMessage(buf);
            final long observationDomainId = messageDescription.getHeader().observationDomainId();
            final long distinctTemplateIds = messageDescription.dataSets().stream().map(ShallowDataSet::templateId).distinct().count();
            if (distinctTemplateIds > MAX_TEMPLATE_IDS_PER_MESSAGE) {
                LOG.debug("IPFIX message from [{}] references [{}] template IDs, more than the limit of [{}], discarding message.",
                        remoteAddress, distinctTemplateIds, MAX_TEMPLATE_IDS_PER_MESSAGE);
                return new Result(null, false);
            }
            addTemplateKeyInCache(remoteAddress, messageDescription, observationDomainId);
            addOptionsTemplateKeyInCache(remoteAddress, messageDescription, observationDomainId);

            // TODO handle options data sets. They cannot be decoded yet, so they are skipped instead of waiting for a
            //  template that never arrives in the template cache, which would also hold back the other data sets.
            final Set<ShallowDataSet> dataSets = messageDescription.dataSets().stream()
                    .filter(dataSet -> !isOptionsDataSet(remoteAddress, observationDomainId, dataSet))
                    .collect(Collectors.toSet());
            final Set<Integer> referencedTemplateIds = dataSets.stream()
                    .map(ShallowDataSet::templateId)
                    .collect(Collectors.toSet());

            // collects all data records that are now ready to be sent
            final Set<ShallowDataSet> packetsToSendCollection = new HashSet<>();

            // the set of template records to include in the newly created message that is our "aggregate result"
            final Set<Integer> bufferedTemplateIdList = new HashSet<>();

            if (!messageDescription.declaredTemplateIds().isEmpty()) {
                // if we have new templates, look for buffered data records that we have all the templates for now
                final Set<Integer> knownTemplateIdsList = new HashSet<>();
                collectAllTemplateIds(remoteAddress, observationDomainId, knownTemplateIdsList);

                handleBufferedPackets(packetsToSendCollection, bufferedTemplateIdList, knownTemplateIdsList,
                        TemplateKey.idForExporter(remoteAddress, observationDomainId));
            }
            boolean packetBuffered = false;

            // the list of template keys to return in the result ( TODO this copies all of the templates all the time :( )
            // only use the templates of the current exporter: the journal message keys templates by template id alone,
            // so templates of other exporters using the same template id would overwrite the ones of this exporter
            final Set<TemplateKey> templatesList = new HashSet<>();
            for (TemplateKey templateKey : templateCache.asMap().keySet()) {
                if (Objects.equals(templateKey.getRemoteAddress(), remoteAddress) && templateKey.getObservationDomainId() == observationDomainId) {
                    templatesList.add(templateKey);
                }
            }

            bufferedTemplateIdList.addAll(referencedTemplateIds);
            LOG.debug("Finding the needed templates for the buffered and current packets");
            for (int templateId : bufferedTemplateIdList) {
                final TemplateKey templateKey = new TemplateKey(remoteAddress, observationDomainId, templateId);
                final Object template = templateCache.getIfPresent(templateKey);

                if (template == null) {
                    LOG.debug("Template is null, packet needs to be buffered until templates have been received.");
                    packetBuffered = true;
                } else {
                    LOG.debug("Template [{}] has been added to template list.", templateKey);
                    templatesList.add(templateKey);
                }
            }

            // if we have buffered this packet, don't try to process it now. we still need all the templates for it
            if (packetBuffered) {
                LOG.debug("Packet has been buffered and will not be processed now, returning result.");
                return new Result(null, bufferDataSets(TemplateKey.idForExporter(remoteAddress, observationDomainId), dataSets));
            }

            if (!bufferedTemplateIdList.isEmpty()) {
                packetsToSendCollection.addAll(dataSets);
            }

            // if we didn't buffer anything but also didn't have anything queued that can be processed, don't proceed.
            if (packetsToSendCollection.isEmpty()) {
                LOG.debug("Packet has not been buffered and no packet is queued.");
                return new Result(null, true);
            }

            final IpfixJournal.RawIpfix.Builder journalBuilder = IpfixJournal.RawIpfix.newBuilder();
            buildJournalObject(packetsToSendCollection, templatesList, journalBuilder);
            final IpfixJournal.RawIpfix rawIpfix = journalBuilder.build();
            return getCompleteResult(rawIpfix);

        } catch (Exception e) {
            LOG.error("Unable to aggregate IPFIX message due to the following error ", e);
            return new Result(null, false);
        }
    }

    public void buildJournalObject(Set<ShallowDataSet> packetsToSendCollection, Set<TemplateKey> templatesList, IpfixJournal.RawIpfix.Builder journalBuilder) {
        LOG.debug("Assembling the packet with necessary templates and data records which include the templates needed.");
        for (TemplateKey templateKey : templatesList) {
            final ShallowTemplateSet.Record record = templateCache.getIfPresent(templateKey);
            journalBuilder.putTemplates(templateKey.getTemplateId(), ByteString.copyFrom(record.getRecordBytes()));
        }

        // TODO write out options template sets, too

        // in IPFIX a data set contains records for the same template id, so we can just dump the entire set and don't
        // have to deal with records at all
        LOG.debug("IPFIX data set has been processed for the same template id, adding data set to IPFIX journal.");
        for (ShallowDataSet dataSet : packetsToSendCollection) {
            journalBuilder.addDataSets(IpfixJournal.DataSet.newBuilder()
                                                           .setTemplateId(dataSet.templateId())
                                                           .setTimestampEpochSeconds(dataSet.epochSeconds())
                                                           .setDataRecords(ByteString.copyFrom(dataSet.content()))
                                                           .build());
        }
    }

    public Result getCompleteResult(IpfixJournal.RawIpfix rawIpfix) {
        LOG.debug("Raw ipfix object complete, returning result.");
        return new Result(Unpooled.wrappedBuffer(rawIpfix.toByteArray()), true);
    }

    public void handleBufferedPackets(Set<ShallowDataSet> packetsToSendCollection, Set<Integer> bufferedTemplateIdList,
                                      Set<Integer> knownTemplateIdsList, TemplateKey exporterKey) {
        synchronized (bufferLock) {
            final BufferedDataSets bufferedDataSets = packetCache.getIfPresent(exporterKey);
            if (bufferedDataSets == null) {
                return;
            }
            LOG.debug("Buffered packets detected in the packet cache.");
            int addedPackets = 0;
            final Iterator<ShallowDataSet> iterator = bufferedDataSets.dataSets.iterator();
            while (iterator.hasNext()) {
                final ShallowDataSet previousPacket = iterator.next();
                // are all templates the packet references there?
                if (knownTemplateIdsList.contains(previousPacket.templateId())) {
                    LOG.debug("Packet contains template id from a known template, adding to packets to send set.");
                    packetsToSendCollection.add(previousPacket);
                    bufferedTemplateIdList.add(previousPacket.templateId());
                    iterator.remove();
                    bufferedDataSets.bytes -= weight(previousPacket);
                    bufferedBytes -= weight(previousPacket);
                    addedPackets++;
                }
            }
            LOG.debug("Processing [{}] previously buffered packets, [{}] packets require more templates.", addedPackets, bufferedDataSets.dataSets.size());
            if (bufferedDataSets.dataSets.isEmpty()) {
                packetCache.invalidate(exporterKey);
            }
        }
    }

    // Returns false if a buffer limit was reached.
    private boolean bufferDataSets(TemplateKey exporterKey, Set<ShallowDataSet> dataSets) {
        final long weight = dataSets.stream().mapToLong(IpfixAggregator::weight).sum();
        synchronized (bufferLock) {
            if (bufferedBytes + weight > MAX_BUFFERED_BYTES) {
                packetCache.cleanUp(); // remove expired entries first
            }
            if (bufferedBytes + weight > MAX_BUFFERED_BYTES) {
                LOG.debug("IPFIX buffer is full ([{}] bytes), discarding message from [{}].", bufferedBytes, exporterKey);
                return false;
            }
            final BufferedDataSets bufferedDataSets;
            try {
                bufferedDataSets = packetCache.get(exporterKey, BufferedDataSets::new);
            } catch (ExecutionException ignored) {
                return false; // the loader cannot fail, it only creates a new buffer
            }
            if (bufferedDataSets.bytes + weight > MAX_BUFFERED_BYTES_PER_EXPORTER) {
                LOG.debug("IPFIX buffer for [{}] is full ([{}] bytes), discarding message.", exporterKey, bufferedDataSets.bytes);
                return false;
            }
            bufferedDataSets.dataSets.addAll(dataSets);
            bufferedDataSets.bytes += weight;
            bufferedBytes += weight;
            return true;
        }
    }

    private static long weight(ShallowDataSet dataSet) {
        return (long) dataSet.content().length + ENTRY_OVERHEAD_BYTES;
    }

    // The data sets buffered for one exporter, guarded by bufferLock.
    private static class BufferedDataSets {
        private final List<ShallowDataSet> dataSets = new ArrayList<>();
        private long bytes = 0;

        // Removes all data sets and returns the bytes they accounted for.
        private long clear() {
            final long released = bytes;
            dataSets.clear();
            bytes = 0;
            return released;
        }
    }

    public void collectAllTemplateIds(@Nullable SocketAddress remoteAddress, long observationDomainId, Set<Integer> knownTemplateIdsList) {
        LOG.debug("Collecting all templateIds from templateKeys stored in templateCache.");
        for (TemplateKey templateKey : templateCache.asMap().keySet()) {
            if (Objects.equals(templateKey.getRemoteAddress(), remoteAddress) && templateKey.getObservationDomainId() == observationDomainId) {
                final Integer templateId = templateKey.getTemplateId();
                knownTemplateIdsList.add(templateId);
            }
        }
    }

    public void addTemplateKeyInCache(@Nullable SocketAddress remoteAddress, IpfixParser.MessageDescription messageDescription, long observationDomainId) {
        for (Integer templateId : messageDescription.declaredTemplateIds()) {
            final TemplateKey templateKey = new TemplateKey(remoteAddress, observationDomainId, templateId);
            LOG.debug("Created template key with remote address [{}], observation domain ID [{}] and " +
                      "template ID [{}].", templateKey.getRemoteAddress(), templateKey.getObservationDomainId(), templateKey.getTemplateId());

            templateCache.put(templateKey, messageDescription.getTemplateRecord(templateId));
            optionsTemplateCache.invalidate(templateKey);
            LOG.debug("Saving templates key (raw bytes) in template cache to combine in new message later.");
        }
    }

    private void addOptionsTemplateKeyInCache(@Nullable SocketAddress remoteAddress, IpfixParser.MessageDescription messageDescription, long observationDomainId) {
        for (ShallowOptionsTemplateSet.Record record : messageDescription.optionsTemplateRecords()) {
            final TemplateKey templateKey = new TemplateKey(remoteAddress, observationDomainId, record.getTemplateId());
            LOG.debug("Saving options template key [{}] in options template cache.", templateKey);
            optionsTemplateCache.put(templateKey, record);
            templateCache.invalidate(templateKey);
        }
    }

    private boolean isOptionsDataSet(@Nullable SocketAddress remoteAddress, long observationDomainId, ShallowDataSet dataSet) {
        final TemplateKey templateKey = new TemplateKey(remoteAddress, observationDomainId, dataSet.templateId());
        if (optionsTemplateCache.getIfPresent(templateKey) != null) {
            LOG.debug("Skipping data set for options template [{}], options data is not supported yet.", templateKey);
            return true;
        }
        return false;
    }
}
