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
package org.graylog2.plugin;

import com.codahale.metrics.Meter;
import com.eaio.uuid.UUID;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.common.annotations.VisibleForTesting;
import com.google.common.base.CharMatcher;
import com.google.common.base.Function;
import com.google.common.base.Joiner;
import com.google.common.base.Objects;
import com.google.common.base.Preconditions;
import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableMap;
import com.google.common.collect.ImmutableSet;
import com.google.common.collect.Iterables;
import com.google.common.collect.Iterators;
import com.google.common.collect.Maps;
import com.google.common.collect.Sets;
import com.google.common.net.InetAddresses;
import com.google.common.primitives.Ints;
import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.StringUtils;
import org.graylog.failure.FailureCause;
import org.graylog.failure.ProcessingFailureCause;
import org.graylog2.indexer.indexset.IndexSet;
import org.graylog2.indexer.messages.Indexable;
import org.graylog2.plugin.streams.Stream;
import org.graylog2.plugin.utilities.date.DateTimeConverter;
import org.graylog2.plugin.utilities.ratelimitedlog.RateLimitedLogFactory;
import org.graylog2.shared.messageq.Acknowledgeable;
import org.graylog2.shared.utilities.ExceptionUtils;
import org.joda.time.DateTime;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import javax.annotation.concurrent.NotThreadSafe;
import java.net.InetAddress;
import java.time.Duration;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;
import java.util.stream.Collectors;

import static com.google.common.base.CharMatcher.anyOf;
import static com.google.common.base.CharMatcher.inRange;
import static com.google.common.base.Predicates.equalTo;
import static com.google.common.base.Predicates.not;
import static org.graylog.collectors.input.CollectorIngestCodec.FIELD_AGENT_FLEET_ID;
import static org.graylog.collectors.input.CollectorIngestCodec.FIELD_AGENT_ID;
import static org.graylog.collectors.input.CollectorIngestCodec.FIELD_AGENT_RECEIVER_TYPE;
import static org.graylog.collectors.input.CollectorIngestCodec.FIELD_AGENT_SOURCE_ID;
import static org.graylog.schema.GraylogSchemaFields.FIELD_ILLUMINATE_EVENT_CATEGORY;
import static org.graylog.schema.GraylogSchemaFields.FIELD_ILLUMINATE_EVENT_SUBCATEGORY;
import static org.graylog.schema.GraylogSchemaFields.FIELD_ILLUMINATE_EVENT_TYPE;
import static org.graylog.schema.GraylogSchemaFields.FIELD_ILLUMINATE_EVENT_TYPE_CODE;
import static org.graylog.schema.GraylogSchemaFields.FIELD_ILLUMINATE_GIM_EVENT_CATEGORY;
import static org.graylog.schema.GraylogSchemaFields.FIELD_ILLUMINATE_GIM_EVENT_CLASS;
import static org.graylog.schema.GraylogSchemaFields.FIELD_ILLUMINATE_GIM_EVENT_TYPE;
import static org.graylog.schema.GraylogSchemaFields.FIELD_ILLUMINATE_GIM_EVENT_TYPE_CODE;
import static org.graylog.schema.GraylogSchemaFields.FIELD_ILLUMINATE_GIM_TAGS;
import static org.graylog.schema.GraylogSchemaFields.FIELD_ILLUMINATE_GIM_VERSION;
import static org.graylog.schema.GraylogSchemaFields.FIELD_ILLUMINATE_TAGS;
import static org.graylog.schema.SecurityFields.FIELD_ASSOCIATED_ASSETS;
import static org.graylog2.plugin.Tools.buildElasticSearchTimeFormat;
import static org.joda.time.DateTimeZone.UTC;

@NotThreadSafe
public class Message implements Messages, Indexable, Acknowledgeable {
    private static final Logger LOG = LoggerFactory.getLogger(Message.class);
    private static final Logger RATE_LIMITED_LOG = RateLimitedLogFactory.createRateLimitedLog(LOG, 3, Duration.ofMinutes(1));

    /**
     * The "_id" is used as document ID to address the document in Elasticsearch.
     * TODO: We might want to use the "gl2_message_id" for this in the future to reduce storage and avoid having
     *       basically two different message IDs. To do that we have to check if switching to a different ID format
     *       breaks anything with regard to expectations in other code and existing data in Elasticsearch.
     */
    public static final String FIELD_ID = "_id";

    public static final String FIELD_INDEX = "_index";

    public static final String FIELD_MESSAGE = "message";
    public static final String FIELD_FULL_MESSAGE = "full_message";
    public static final String FIELD_SOURCE = "source";
    public static final String FIELD_TIMESTAMP = "timestamp";
    public static final String FIELD_LEVEL = "level";
    public static final String FIELD_STREAMS = "streams";
    public static final String FIELD_FAILED_MESSAGE_STREAMS = "failed_message_streams";
    /**
     * Graylog is writing internal metadata to messages using this field prefix. Users must not use this prefix for
     * custom message fields.
     */
    public static final String INTERNAL_FIELD_PREFIX = "gl2_";

    /**
     * Will be set to the accounted message size in bytes.
     */
    public static final String FIELD_GL2_ACCOUNTED_MESSAGE_SIZE = "gl2_accounted_message_size";

    /**
     * Will be set to the raw input message size in bytes (payload size at the transport layer).
     */
    public static final String FIELD_GL2_INPUT_MESSAGE_SIZE = "gl2_input_message_size";

    /**
     * This is the message ID. It will be set to a {@link de.huxhorn.sulky.ulid.ULID} during processing.
     * <p></p>
     * <b>Attention:</b> This is currently NOT the "_id" field which is used as ID for the document in Elasticsearch!
     * <p></p>
     * <h3>Implementation notes</h3>
     * We are not using the UUID in "_id" for this field because of the following reasons:
     * <ul>
     *     <li>Using ULIDs results in shorter IDs (26 characters for ULID vs 36 for UUID) and thus reduced storage usage</li>
     *     <li>They are guaranteed to be lexicographically sortable (UUIDs are only lexicographically sortable when time-based ones are used)</li>
     * </ul>
     *
     * See: <a href="https://github.com/Graylog2/graylog2-server/issues/5994">...</a>
     */
    public static final String FIELD_GL2_MESSAGE_ID = "gl2_message_id";

    /**
     * Not a field, but an alias to the field we automatically use to determine the second sort order.
     * This currently points to {@code gl2_message_id}.
     */
    public static final String GL2_SECOND_SORT_FIELD = "gl2_second_sort_field";

    /**
     * Can be set to indicate a message processing error. (e.g. set by the pipeline interpreter when an error occurs)
     */
    public static final String FIELD_GL2_PROCESSING_ERROR = "gl2_processing_error";

    /**
     * Will be set to the message processing time after all message processors have been run.
     */
    public static final String FIELD_GL2_PROCESSING_TIMESTAMP = "gl2_processing_timestamp";

    /**
     * Will be set to the message receive time at the input.
     */
    public static final String FIELD_GL2_RECEIVE_TIMESTAMP = "gl2_receive_timestamp";

    /**
     * Will be set to the original timestamp of the message, if the timestamp was normalized.
     */
    public static final String FIELD_GL2_ORIGINAL_TIMESTAMP = "gl2_original_timestamp";

    /**
     * Reflects the time span from receiving the message till sending it to the output in milliseconds.
     * Will be set after all message processors have been run.
     */
    public static final String FIELD_GL2_PROCESSING_DURATION_MS = "gl2_processing_duration_ms";

    /**
     * Will be set to the hostname of the source node that sent a message. (if reverse lookup is enabled)
     */
    public static final String FIELD_GL2_REMOTE_HOSTNAME = "gl2_remote_hostname";

    /**
     * Will be set to the IP address of the source node that sent a message.
     */
    public static final String FIELD_GL2_REMOTE_IP = "gl2_remote_ip";

    /**
     * Will be set to the socket port of the source node that sent a message.
     */
    public static final String FIELD_GL2_REMOTE_PORT = "gl2_remote_port";

    /**
     * Can be set to the collector ID that sent a message. (e.g. used in the beats codec)
     */
    public static final String FIELD_GL2_SOURCE_COLLECTOR = "gl2_source_collector";

    /**
     * @deprecated This was used in the legacy collector/sidecar system and contained the database ID of the collector input.
     */
    @Deprecated
    public static final String FIELD_GL2_SOURCE_COLLECTOR_INPUT = "gl2_source_collector_input";

    /**
     * Will be set to the ID of the input that received the message.
     */
    public static final String FIELD_GL2_SOURCE_INPUT = "gl2_source_input";

    /*
     * Will be set to the id of the forwarder input that was used to receive this message from the forwarder
     */
    public static final String FIELD_GL2_FORWARDER_INPUT = "gl2_forwarder_input";

    /**
     * Will be set to the ID of the cluster that forwarded the message.
     */
    public static final String FIELD_GL2_SOURCE_CLUSTER_ID = "gl2_source_cluster_id";

    /**
     * Will be set to the ID of the node that forwarded the message.
     */
    public static final String FIELD_GL2_SOURCE_NODE_ID = "gl2_source_node_id";

    /**
     * Will be set to the ID of the node that received the message.
     */
    public static final String FIELD_GL2_SOURCE_NODE = "gl2_source_node";

    /**
     * @deprecated This was used with the now removed radio system and contained the ID of a radio node.
     * TODO: Due to be removed in Graylog 3.x
     */
    @Deprecated
    public static final String FIELD_GL2_SOURCE_RADIO = "gl2_source_radio";

    /**
     * @deprecated This was used with the now removed radio system and contained the input ID of a radio node.
     * TODO: Due to be removed in Graylog 3.x
     */
    @Deprecated
    public static final String FIELD_GL2_SOURCE_RADIO_INPUT = "gl2_source_radio_input";

    // Matches whole field names containing a-z, A-Z, 0-9, period char, -, or @.
    private static final CharMatcher VALID_KEY_CHAR_MATCHER = inRange('a', 'z').or(inRange('A', 'Z')).or(inRange('0', '9')).or(anyOf(".@-_")).precomputed();
    private static final CharMatcher INVALID_KEY_CHAR_MATCHER = VALID_KEY_CHAR_MATCHER.negate().precomputed();

    private static final char KEY_REPLACEMENT_CHAR = '_';

    private static final ImmutableSet<String> GRAYLOG_FIELDS = ImmutableSet.of(
            FIELD_GL2_ACCOUNTED_MESSAGE_SIZE,
            FIELD_GL2_INPUT_MESSAGE_SIZE,
            FIELD_GL2_PROCESSING_ERROR,
            FIELD_GL2_PROCESSING_DURATION_MS,
            FIELD_GL2_PROCESSING_TIMESTAMP,
            FIELD_GL2_RECEIVE_TIMESTAMP,
            FIELD_GL2_REMOTE_HOSTNAME,
            FIELD_GL2_REMOTE_IP,
            FIELD_GL2_REMOTE_PORT,
            FIELD_GL2_SOURCE_CLUSTER_ID,
            FIELD_GL2_SOURCE_COLLECTOR,
            FIELD_GL2_SOURCE_COLLECTOR_INPUT,
            FIELD_GL2_SOURCE_INPUT,
            FIELD_GL2_SOURCE_NODE,
            FIELD_GL2_SOURCE_NODE_ID,
            FIELD_GL2_SOURCE_RADIO,
            FIELD_GL2_SOURCE_RADIO_INPUT,
            FIELD_GL2_FORWARDER_INPUT
    );

    // Graylog Illuminate Fields
    private static final Set<String> ILLUMINATE_FIELDS = ImmutableSet.of(
            FIELD_ILLUMINATE_EVENT_CATEGORY,
            FIELD_ILLUMINATE_EVENT_SUBCATEGORY,
            FIELD_ILLUMINATE_EVENT_TYPE,
            FIELD_ILLUMINATE_EVENT_TYPE_CODE,
            FIELD_ILLUMINATE_TAGS,
            FIELD_ILLUMINATE_GIM_EVENT_CLASS,
            FIELD_ILLUMINATE_GIM_EVENT_CATEGORY,
            FIELD_ILLUMINATE_GIM_EVENT_TYPE,
            FIELD_ILLUMINATE_GIM_EVENT_TYPE_CODE,
            FIELD_ILLUMINATE_GIM_TAGS,
            FIELD_ILLUMINATE_GIM_VERSION,
            FIELD_ASSOCIATED_ASSETS
    );

    private static final Set<String> COLLECTOR_FIELDS = ImmutableSet.of(
            FIELD_AGENT_RECEIVER_TYPE,
            FIELD_AGENT_SOURCE_ID,
            FIELD_AGENT_FLEET_ID,
            FIELD_AGENT_ID
    );

    private static final ImmutableSet<String> CORE_MESSAGE_FIELDS = ImmutableSet.of(
            FIELD_MESSAGE,
            FIELD_SOURCE,
            FIELD_TIMESTAMP,
            FIELD_GL2_MESSAGE_ID,
            GL2_SECOND_SORT_FIELD
    );

    private static final ImmutableSet<String> ES_FIELDS = ImmutableSet.of(
            // ElasticSearch fields.
            FIELD_ID,
            "_ttl",
            "_source",
            "_all",
            FIELD_INDEX,
            "_type",
            "_score"
    );

    public static final Set<String> SEARCHABLE_ES_FIELDS = Set.of(FIELD_INDEX, FIELD_ID);

    /**
     * Fields that have dedicated accessors on a message ({@link #getId()}, {@link #getMessage()},
     * {@link #getSource()} and {@link #getTimestamp()}) and are therefore usually serialized separately from the
     * remaining fields.
     */
    public static final Set<String> STANDARD_FIELDS = Set.of(FIELD_ID, FIELD_MESSAGE, FIELD_SOURCE, FIELD_TIMESTAMP);

    public static final ImmutableSet<String> RESERVED_SETTABLE_FIELDS = new ImmutableSet.Builder<String>()
            .addAll(GRAYLOG_FIELDS)
            .addAll(CORE_MESSAGE_FIELDS)
            .build();
    public static final ImmutableSet<String> FIELDS_UNCHANGEABLE_BY_CUSTOM_MAPPINGS = new ImmutableSet.Builder<String>()
            .addAll(RESERVED_SETTABLE_FIELDS)
            .add(FIELD_STREAMS)
            .add(FIELD_FAILED_MESSAGE_STREAMS)
            .build();

    public static final ImmutableSet<String> RESERVED_FIELDS = new ImmutableSet.Builder<String>()
            .addAll(RESERVED_SETTABLE_FIELDS)
            .addAll(ES_FIELDS)
            .build();

    public static final ImmutableSet<String> FILTERED_FIELDS = new ImmutableSet.Builder<String>()
            .addAll(GRAYLOG_FIELDS)
            .addAll(ES_FIELDS)
            .add(FIELD_STREAMS)
            .add(FIELD_FULL_MESSAGE)
            .build();

    private static final ImmutableSet<String> REQUIRED_FIELDS = ImmutableSet.of(
            FIELD_MESSAGE, FIELD_ID
    );

    @Deprecated
    public static final Function<Message, String> ID_FUNCTION = new MessageIdFunction();

    private final Map<String, Object> fields = Maps.newHashMap();
    private Set<Stream> streams = Sets.newHashSet();
    private Set<IndexSet> indexSets = Sets.newHashSet();
    private String sourceInputId;

    // Used for drools to filter out messages.
    private boolean filterOut = false;
    /**
     * The offset the message originally had in the journal it was read from. This will be MIN_VALUE if no journal
     * was involved.
     */
    private Object messageQueueId;
    private int sequenceNr = 0;

    private DateTime receiveTime;
    private DateTime processingTime;

    private ArrayList<Recording> recordings;

    /**
     * A metadata map for storing custom-defined attributes that need to accompany the message throughout the
     * processing lifecycle. The value is intentionally not initialized by default, to avoid allocating unneeded
     * memory for messages that don't need to use metadata.
     */
    private Map<String, Object> metadata;

    private com.codahale.metrics.Counter sizeCounter = new com.codahale.metrics.Counter();

    private List<ProcessingError> processingErrors;

    // Indicates if a message is supposed to be accounted for license usage. Except for some special cases, this will
    // usually be true.
    private final boolean accounted;

    private static final IdentityHashMap<Class<?>, Integer> classSizes = Maps.newIdentityHashMap();

    static {
        classSizes.put(byte.class, 1);
        classSizes.put(Byte.class, 1);

        classSizes.put(char.class, 2);
        classSizes.put(Character.class, 2);

        classSizes.put(short.class, 2);
        classSizes.put(Short.class, 2);

        classSizes.put(boolean.class, 4);
        classSizes.put(Boolean.class, 4);

        classSizes.put(int.class, 4);
        classSizes.put(Integer.class, 4);

        classSizes.put(float.class, 4);
        classSizes.put(Float.class, 4);

        classSizes.put(long.class, 8);
        classSizes.put(Long.class, 8);

        classSizes.put(double.class, 8);
        classSizes.put(Double.class, 8);

        classSizes.put(DateTime.class, 8);
        classSizes.put(Date.class, 8);
        classSizes.put(ZonedDateTime.class, 8);
    }

    // Intentionally package-private to enforce MessageFactory usage.
    Message(final String message, final String source, final DateTime timestamp, boolean accounted) {
        this.accounted = accounted;
        fields.put(FIELD_ID, new UUID().toString());
        addRequiredField(FIELD_MESSAGE, message);
        addRequiredField(FIELD_SOURCE, source);
        addRequiredField(FIELD_TIMESTAMP, timestamp);
    }

    // Intentionally package-private to enforce MessageFactory usage.
    Message(final String message, final String source, final DateTime timestamp) {
        this(message, source, timestamp, true);
    }

    Message(final Map<String, Object> fields, boolean accounted) {
        this((String) fields.get(FIELD_ID), Maps.filterKeys(fields, not(equalTo(FIELD_ID))), accounted);
    }

    // Intentionally package-private to enforce MessageFactory usage.
    Message(final Map<String, Object> fields) {
        this(fields, true);
    }

    // Intentionally package-private to enforce MessageFactory usage.
    Message(String id, Map<String, Object> newFields, boolean accounted) {
        this.accounted = accounted;
        Preconditions.checkArgument(id != null, "message id cannot be null");
        fields.put(FIELD_ID, id);
        addFields(newFields);
    }

    // Intentionally package-private to enforce MessageFactory usage.
    Message(String id, Map<String, Object> newFields) {
        this(id, newFields, true);
    }

    public boolean isComplete() {
        for (final String key : REQUIRED_FIELDS) {
            final Object field = getField(key);
            if (field == null || field instanceof String && ((String) field).isEmpty()) {
                if (LOG.isTraceEnabled()) {
                    LOG.trace("Message <{}> is incomplete because the field <{}> is <{}>", fields.get(FIELD_ID), key, field);
                }
                return false;
            }
        }

        return true;
    }

    @Override
    public String getId() {
        return getFieldAs(String.class, FIELD_ID);
    }

    @Override
    public String getMessageId() {
        return getFieldAs(String.class, FIELD_GL2_MESSAGE_ID);
    }

    @Override
    public DateTime getTimestamp() {
        ensureValidTimestamp();
        return getFieldAs(DateTime.class, FIELD_TIMESTAMP).withZone(UTC);
    }

    @Override
    public Map<String, Object> toElasticSearchObject(ObjectMapper objectMapper, @Nonnull final Meter invalidTimestampMeter) {
        final Map<String, Object> obj = Maps.newHashMapWithExpectedSize(REQUIRED_FIELDS.size() + fields.size());

        for (Map.Entry<String, Object> entry : fields.entrySet()) {
            final String key = entry.getKey();
            if (key.equals(FIELD_ID)) {
                continue;
            }

            final Object value = entry.getValue();
            // Elasticsearch does not allow "." characters in keys since version 2.0.
            // See: https://www.elastic.co/guide/en/elasticsearch/reference/2.0/breaking_20_mapping_changes.html#_field_names_may_not_contain_dots
            if (key.contains(".")) {
                final String newKey = key.replace('.', KEY_REPLACEMENT_CHAR);

                // If the message already contains the transformed key, we skip the field and emit a warning.
                // This is still not optimal but better than implementing expensive logic with multiple replacement
                // character options. Conflicts should be rare...
                if (!obj.containsKey(newKey)) {
                    obj.put(newKey, value);
                } else {
                    LOG.warn("Keys must not contain a \".\" character! Ignoring field \"{}\"=\"{}\" in message [{}] - Unable to replace \".\" with a \"{}\" because of key conflict: \"{}\"=\"{}\"",
                            key, value, getId(), KEY_REPLACEMENT_CHAR, newKey, obj.get(newKey));
                    LOG.debug("Full message with \".\" in message key: {}", this);
                }
            } else {
                if (obj.containsKey(key)) {
                    final String newKey = key.replace(KEY_REPLACEMENT_CHAR, '.');
                    // Deliberate warning duplicates because the key with the "." might be transformed before reaching
                    // the duplicate original key with a "_". Otherwise we would silently overwrite the transformed key.
                    LOG.warn("Keys must not contain a \".\" character! Ignoring field \"{}\"=\"{}\" in message [{}] - Unable to replace \".\" with a \"{}\" because of key conflict: \"{}\"=\"{}\"",
                            newKey, fields.get(newKey), getId(), KEY_REPLACEMENT_CHAR, key, value);
                    LOG.debug("Full message with \".\" in message key: {}", this);
                }
                obj.put(key, value);
            }
        }

        obj.put(FIELD_MESSAGE, getMessage());
        obj.put(FIELD_SOURCE, getSource());
        obj.put(FIELD_STREAMS, getStreamIds());
        obj.put(FIELD_GL2_ACCOUNTED_MESSAGE_SIZE, getSize());

        final Object timestampValue = getField(FIELD_TIMESTAMP);
        DateTime dateTime = timestampValue == null ? fallbackForNullTimestamp() : convertToDateTime(timestampValue);
        obj.put(FIELD_TIMESTAMP, buildElasticSearchTimeFormat(dateTime.withZone(UTC)));

        if (processingErrors != null && !processingErrors.isEmpty()) {
            if (processingErrors.stream().anyMatch(processingError -> processingError.getCause().equals(ProcessingFailureCause.InvalidTimestampException))) {
                invalidTimestampMeter.mark();
            }
            obj.put(FIELD_GL2_PROCESSING_ERROR,
                    processingErrors.stream()
                            .map(pe -> pe.getMessage() + " - " + pe.getDetails())
                            .collect(Collectors.joining(", ")));
        }

        return obj;
    }

    public void ensureValidTimestamp() {
        final Object timestampValue = getField(FIELD_TIMESTAMP);
        if (timestampValue instanceof DateTime) {
            return;
        }

        final DateTime dateTime = timestampValue == null ? fallbackForNullTimestamp() : convertToDateTime(timestampValue);
        addField(FIELD_TIMESTAMP, dateTime);
    }

    /**
     * Normalize the timestamp of the message if it is (significantly) in the future:
     * - use the receive time, if it is available and viable
     * - otherwise clamp to current time
     * Default behavior is do nothing.
     *
     * @param gracePeriod do nothing if the timestamp is within this grace period
     */
    public void normalizeTimestamp(Duration gracePeriod) {
        if (gracePeriod == null) {
            return;
        }
        final DateTime timeStamp = getFieldAs(DateTime.class, FIELD_TIMESTAMP).withZone(UTC);
        final DateTime nowUTC = Tools.nowUTC();
        final DateTime threshold = nowUTC.plus(gracePeriod.toMillis());
        if (threshold.isBefore(timeStamp)) {
            DateTime receiveTimeStamp = getReceiveTime();
            if (receiveTimeStamp != null && threshold.isAfter(receiveTimeStamp)) {
                updateTimeStamp(timeStamp, receiveTimeStamp);
            } else {
                updateTimeStamp(timeStamp, nowUTC);
            }
        }
    }

    @VisibleForTesting
    public void updateTimeStamp(DateTime oldTimeStamp, DateTime newTimeStamp) {
        addTimestampField(FIELD_TIMESTAMP, newTimeStamp);
        addTimestampField(FIELD_GL2_ORIGINAL_TIMESTAMP, oldTimeStamp);
    }

    private DateTime convertToDateTime(@Nonnull Object value) {
        try {
            return DateTimeConverter.convertToDateTime(value);
        } catch (IllegalArgumentException e) {
            final String error = "Invalid value for field timestamp in message <" + getId() + ">, forcing to current time.";
            LOG.trace("{}: {}", error, e);
            addProcessingError(new ProcessingError(ProcessingFailureCause.InvalidTimestampException,
                    "Replaced invalid timestamp value in message <" + getId() + "> with current time"
                    , "Value <" + value + "> caused exception: " + ExceptionUtils.getRootCauseMessage(e)));
            return Tools.nowUTC();
        }
    }

    private DateTime fallbackForNullTimestamp() {
        final String error = "<null> value for field timestamp in message <" + getId() + ">, forcing to current time";
        LOG.trace(error);
        return Tools.nowUTC();
    }

    // estimate the byte/char length for a field and its value
    static long sizeForField(@Nonnull String key, @Nonnull Object value) {
        return key.length() + sizeForValue(value);
    }

    @Override
    public String toString() {
        return toString(true);
    }

    public String toDumpString() {
        return toString(false);
    }

    private String toString(boolean truncate) {
        final StringBuilder sb = new StringBuilder();
        sb.append("source: ").append(getField(FIELD_SOURCE)).append(" | ");

        final String message = ObjectUtils.defaultIfNull(getField(FIELD_MESSAGE), "").toString()
                .replace("\\n", "").replace("\\t", "");
        sb.append("message: ");

        if (truncate && message.length() > 225) {
            sb.append(message.substring(0, 225)).append(" (...)");
        } else {
            sb.append(message);
        }

        sb.append(" { ");

        final Map<String, Object> filteredFields = Maps.newHashMap(fields);
        filteredFields.remove(FIELD_SOURCE);
        filteredFields.remove(FIELD_MESSAGE);

        Joiner.on(" | ").withKeyValueSeparator(": ").appendTo(sb, filteredFields);

        sb.append(" }");

        return sb.toString();
    }

    public String getMessage() {
        return getFieldAs(String.class, FIELD_MESSAGE);
    }

    public String getSource() {
        return getFieldAs(String.class, FIELD_SOURCE);
    }

    public void setSource(final String source) {
        final Object previousSource = fields.put(FIELD_SOURCE, source);
        updateSize(FIELD_SOURCE, source, previousSource);
    }

    public void addField(final String key, final Object value) {
        addField(key, value, false);
    }

    private void addTimestampField(final String key, final DateTime value) {
        addField(key, buildElasticSearchTimeFormat(value.withZone(UTC)), false);
    }

    private void addRequiredField(final String key, final Object value) {
        addField(key, value, true);
    }

    private void addField(final String key, final Object value, final boolean isRequiredField) {
        final String trimmedKey = key.trim();

        // Don't accept protected keys. (some are allowed though lol)
        if (isReservedNonSettableField(trimmedKey) || !validKey(trimmedKey)) {
            if (LOG.isDebugEnabled()) {
                LOG.debug("Ignoring invalid or reserved key {} for message {}", trimmedKey, getId());
            } else {
                RATE_LIMITED_LOG.info("Ignoring invalid or reserved key {} for message {}", trimmedKey, getId());
            }
            return;
        }

        final boolean isTimestamp = FIELD_TIMESTAMP.equals(trimmedKey);
        if (value instanceof String) {
            final String str = ((String) value).trim();

            if (isRequiredField || !str.isEmpty()) {
                final Object previousValue = fields.put(trimmedKey, str);
                updateSize(trimmedKey, str, previousValue);
            }
        } else if (isTimestamp && value != null) {
            try {
                final DateTime timeStamp = DateTimeConverter.convertToDateTime(value);
                final Object previousValue = fields.put(FIELD_TIMESTAMP, timeStamp);
                updateSize(trimmedKey, timeStamp, previousValue);
            } catch (IllegalArgumentException ignored) {
            }
        } else if (value != null) {
            final Object previousValue = fields.put(trimmedKey, value);
            updateSize(trimmedKey, value, previousValue);
        }
    }

    private void updateSize(String fieldName, Object newValue, Object previousValue) {
        // don't count internal fields
        if (GRAYLOG_FIELDS.contains(fieldName) || ILLUMINATE_FIELDS.contains(fieldName) || COLLECTOR_FIELDS.contains(fieldName)) {
            return;
        }
        long newValueSize = 0;
        long oldValueSize = 0;
        final long oldSize = sizeCounter.getCount();
        final int keyLength = fieldName.length();
        // if the field is being removed, also subtract the name's length
        if (newValue == null) {
            sizeCounter.dec(keyLength);
        } else {
            newValueSize = sizeForValue(newValue);
            sizeCounter.inc(newValueSize);
        }
        // if the field is new, also count its name's length
        if (previousValue == null) {
            sizeCounter.inc(keyLength);
        } else {
            oldValueSize = sizeForValue(previousValue);
            sizeCounter.dec(oldValueSize);
        }
        if (LOG.isTraceEnabled()) {
            final long newSize = sizeCounter.getCount();
            LOG.trace("[Message size update][{}] key {}/{}, new/old/change: {}/{}/{} total: {}",
                    getId(), fieldName, keyLength, newValueSize, oldValueSize, newSize - oldSize, newSize);
        }
    }

    static long sizeForValue(@Nonnull Object value) {
        long valueSize;
        if (value instanceof CharSequence) {
            valueSize = ((CharSequence) value).length();
        } else {
            final Integer classSize = classSizes.get(value.getClass());
            valueSize = classSize == null ? 0 : classSize;
        }
        return valueSize;
    }

    /**
     * {@inheritDoc}
     * <p>
     * Returns the accumulated size of all message fields when the message is accounted, and {@code 0}
     * when it is not (see {@link #isAccounted()}). Since this value is also stored as
     * {@link #FIELD_GL2_ACCOUNTED_MESSAGE_SIZE}, an unaccounted message records an accounted size of
     * {@code 0}.
     */
    @Override
    public long getSize() {
        return isAccounted() ? sizeCounter.getCount() : 0L;
    }

    /**
     * {@inheritDoc}
     * <p>
     * Returns the raw input size recorded in {@link #FIELD_GL2_INPUT_MESSAGE_SIZE} (set by the decoding
     * layer from the original transport payload), falling back to {@link #getSize()} when no input size
     * was recorded — e.g. for messages created in-process rather than decoded from an input.
     */
    @Override
    @JsonIgnore
    public long getInputMessageSize() {
        final Object value = getField(Message.FIELD_GL2_INPUT_MESSAGE_SIZE);
        return value instanceof Number n ? n.longValue() : getSize();
    }

    /**
     * {@inheritDoc}
     * <p>
     * The flag is fixed at construction (a message is created as excluded via the
     * {@code MessageFactory.createUnaccountedMessage(...)} factory method) and is never toggled
     * between accounted and unaccounted afterward.
     */
    @Override
    @JsonIgnore
    public boolean isAccounted() {
        return accounted;
    }

    /**
     * Checks whether the given field name denotes an internal field, i.e. Graylog metadata (fields starting with
     * {@link #INTERNAL_FIELD_PREFIX}) or the message ID ({@link #FIELD_ID}). Internal fields are not meant to be
     * presented to or processed as user data.
     * <p>
     * Note: this differs from the fields excluded from the message size accounting, which use an explicit list.
     *
     * @param name the field name
     * @return {@code true} if the field is internal
     */
    public static boolean isInternalField(final String name) {
        return (name != null && name.startsWith(INTERNAL_FIELD_PREFIX)) || FIELD_ID.equals(name);
    }

    /**
     * @param name the field name
     * @return {@code true} if the field is reserved and must not be set from outside (e.g. by inputs, extractors or
     * static fields)
     */
    public static boolean isReservedNonSettableField(final String name) {
        return RESERVED_FIELDS.contains(name) && !RESERVED_SETTABLE_FIELDS.contains(name);
    }

    public static boolean validKey(final String key) {
        return VALID_KEY_CHAR_MATCHER.matchesAllOf(key);
    }

    public static String cleanKey(final String key) {
        return INVALID_KEY_CHAR_MATCHER.replaceFrom(key, KEY_REPLACEMENT_CHAR);
    }

    public void addFields(final Map<String, Object> fields) {
        if (fields == null) {
            return;
        }

        for (Map.Entry<String, Object> field : fields.entrySet()) {
            addField(field.getKey(), field.getValue());
        }
    }

    public void removeField(final String key) {
        if (!RESERVED_FIELDS.contains(key)) {
            final Object removedValue = fields.remove(key);
            updateSize(key, null, removedValue);
        }
    }

    public void removeFieldsByValue(Predicate<String> removalPredicate) {
        for (Iterator<Map.Entry<String, Object>> fieldItr = fields.entrySet().iterator(); fieldItr.hasNext(); ) {
            final Map.Entry<String, Object> entry = fieldItr.next();
            if (!RESERVED_FIELDS.contains(entry.getKey()) && entry.getValue() instanceof String valStr && removalPredicate.test(valStr)) {
                fieldItr.remove();
                updateSize(entry.getKey(), null, valStr);
            }
        }
    }

    public <T> T getFieldAs(final Class<T> T, final String key) throws ClassCastException {
        return T.cast(getField(key));
    }

    public Object getField(final String key) {
        return fields.get(key);
    }

    public Map<String, Object> getFields() {
        return ImmutableMap.copyOf(fields);
    }

    /**
     * @param keyFilter predicate on the field name, fields for which it returns {@code true} are included
     * @return an immutable copy of the fields whose names match the given filter
     */
    public Map<String, Object> getFields(final Predicate<String> keyFilter) {
        return ImmutableMap.copyOf(Maps.filterKeys(fields, keyFilter::test));
    }

    public Iterable<Map.Entry<String, Object>> getFieldsEntries() {
        return Iterables.unmodifiableIterable(fields.entrySet());
    }

    public int getFieldCount() {
        return fields.size();
    }

    public boolean hasField(String field) {
        return fields.containsKey(field);
    }

    public Set<String> getFieldNames() {
        return Collections.unmodifiableSet(fields.keySet());
    }

    @Deprecated
    public void setStreams(final List<Stream> streams) {
        this.streams = Sets.newHashSet(streams);
    }

    /**
     * Get the streams this message is currently routed to.
     *
     * @return an immutable copy of the current set of assigned streams, empty if no streams have been assigned
     */
    public Set<Stream> getStreams() {
        return ImmutableSet.copyOf(this.streams);
    }

    /**
     * Returns a lightweight, unmodifiable view of the streams this message is currently routed to.
     * Unlike {@link #getStreams()}, this does not create a copy — changes to the message's streams
     * will be reflected in the returned set. Only use this when the set is consumed immediately
     * (e.g. iteration, streaming) and not held across operations that may mutate the message.
     */
    @JsonIgnore
    public Set<Stream> getStreamsUnmodifiable() {
        return Collections.unmodifiableSet(this.streams);
    }

    /**
     * Assign the given stream to this message. An already assigned instance of the same stream is replaced.
     *
     * @param stream the stream to route this message into
     */
    public void addStream(Stream stream) {
        final boolean replaced = streams.removeIf(s -> s != stream && isSameStream(s, stream));
        if (replaced) {
            rebuildIndexSets();
        }
        indexSets.add(stream.getIndexSet());
        if (streams.add(stream) && !replaced) {
            sizeCounter.inc(8);
            if (LOG.isTraceEnabled()) {
                LOG.trace("[Message size update][{}] stream added: {}", getId(), sizeCounter.getCount());
            }
        }
    }

    /**
     * Assign all of the streams to this message.
     *
     * @param newStreams an iterable of Stream objects
     */
    public void addStreams(Iterable<Stream> newStreams) {
        for (final Stream stream : newStreams) {
            addStream(stream);
        }
    }

    /**
     * Remove the stream assignment from this message.
     *
     * @param stream the stream assignment to remove this message from
     * @return <tt>true</tt> if this message was assigned to the stream
     */
    public boolean removeStream(Stream stream) {
        final boolean removed = streams.removeIf(s -> isSameStream(s, stream));

        if (removed) {
            rebuildIndexSets();
            sizeCounter.dec(8);
            if (LOG.isTraceEnabled()) {
                LOG.trace("[Message size update][{}] stream removed: {}", getId(), sizeCounter.getCount());
            }
        }

        return removed;
    }

    // Stream instances from different caches can differ in value (e.g. index set config) while representing the same stream.
    private static boolean isSameStream(Stream a, Stream b) {
        final String id = a.getId();
        return id != null ? id.equals(b.getId()) : a.equals(b);
    }

    private void rebuildIndexSets() {
        indexSets.clear();
        for (Stream s : streams) {
            indexSets.add(s.getIndexSet());
        }
    }

    /**
     * Return the index sets for this message based on the assigned streams.
     *
     * @return index sets
     */
    public Set<IndexSet> getIndexSets() {
        return ImmutableSet.copyOf(this.indexSets);
    }

    @SuppressWarnings("unchecked")
    public Set<String> getStreamIds() {
        Collection<String> streamField;
        try {
            streamField = getFieldAs(Collection.class, FIELD_STREAMS);
        } catch (ClassCastException e) {
            LOG.trace("Couldn't cast {} to List", FIELD_STREAMS, e);
            streamField = Collections.emptySet();
        }

        final Set<String> streamIds = streamField == null ? new HashSet<>(streams.size()) : new HashSet<>(streamField);
        for (Stream stream : streams) {
            streamIds.add(stream.getId());
        }

        return streamIds;
    }

    public void setFilterOut(final boolean filterOut) {
        this.filterOut = filterOut;
    }

    public boolean getFilterOut() {
        return this.filterOut;
    }

    public void setSourceInputId(String sourceInputId) {
        this.sourceInputId = sourceInputId;
    }

    public String getSourceInputId() {
        return sourceInputId;
    }

    // drools seems to need the "get" prefix
    @Deprecated
    public boolean getIsSourceInetAddress() {
        return fields.containsKey(FIELD_GL2_REMOTE_IP);
    }

    public InetAddress getInetAddress() {
        if (!fields.containsKey(FIELD_GL2_REMOTE_IP)) {
            return null;
        }
        final String ipAddr = (String) fields.get(FIELD_GL2_REMOTE_IP);
        try {
            return InetAddresses.forString(ipAddr);
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    public void setJournalOffset(long journalOffset) {
        this.messageQueueId = journalOffset;
    }

    /**
     * @deprecated Use {@link #getMessageQueueId()} instead.
     */
    @Deprecated
    public long getJournalOffset() {
        if (messageQueueId == null) {
            return Long.MIN_VALUE;
        }
        return (long) messageQueueId;
    }

    public void setMessageQueueId(Object messageQueueId) {
        this.messageQueueId = messageQueueId;
    }

    public void setSequenceNr(int sequenceNr) {
        this.sequenceNr = sequenceNr;
    }

    public int getSequenceNr() {
        return sequenceNr;
    }

    @Override
    @Nullable
    public Object getMessageQueueId() {
        return messageQueueId;
    }

    @Override
    @Nullable
    public DateTime getReceiveTime() {
        return receiveTime;
    }

    /**
     * Sets the Message receive time.
     * The time is taken from the receive time of the message, before it was written to the journal.
     *
     * @param receiveTime the new receive timestamp
     */
    public void setReceiveTime(DateTime receiveTime) {
        if (receiveTime != null) {
            this.receiveTime = receiveTime;
            addTimestampField(FIELD_GL2_RECEIVE_TIMESTAMP, receiveTime);
        }
    }

    @Nullable
    public DateTime getProcessingTime() {
        return processingTime;
    }

    /**
     * Sets the Message processing Time.
     * The processing time should only be set once all message processors have finished.
     * This is usually done in the {@link org.graylog2.shared.buffers.processors.ProcessBufferProcessor}
     *
     * @param processingTime the new processing timestamp
     */
    public void setProcessingTime(DateTime processingTime) {
        if (processingTime != null) {
            this.processingTime = processingTime;
            addTimestampField(FIELD_GL2_PROCESSING_TIMESTAMP, processingTime);
            if (getReceiveTime() != null) {
                final long duration = processingTime.getMillis() - getReceiveTime().getMillis();
                addField(FIELD_GL2_PROCESSING_DURATION_MS, Ints.saturatedCast(duration));
            }
        }
    }

    // helper methods to optionally record timing information per message, useful for debugging or benchmarking
    // not thread safe!
    public void recordTiming(ServerStatus serverStatus, String name, long elapsedNanos) {
        if (shouldNotRecord(serverStatus)) {
            return;
        }
        lazyInitRecordings();
        recordings.add(Recording.timing(name, elapsedNanos));
    }

    public void recordCounter(ServerStatus serverStatus, String name, int counter) {
        if (shouldNotRecord(serverStatus)) {
            return;
        }
        lazyInitRecordings();
        recordings.add(Recording.counter(name, counter));
    }

    public String recordingsAsString() {
        if (hasRecordings()) {
            return Joiner.on(", ").join(recordings);
        }
        return "";
    }

    public boolean hasRecordings() {
        return recordings != null && recordings.isEmpty();
    }

    private void lazyInitRecordings() {
        if (recordings == null) {
            recordings = new ArrayList<>();
        }
    }

    private boolean shouldNotRecord(ServerStatus serverStatus) {
        return !serverStatus.getDetailedMessageRecordingStrategy().shouldRecord(this);
    }

    /**
     * Appends another processing error.
     *
     * @param processingError another processing error to be appended.
     *                        Must not be null.
     */
    public void addProcessingError(@Nonnull ProcessingError processingError) {
        if (processingErrors == null) {
            processingErrors = new ArrayList<>();
        }
        processingErrors.add(processingError);
    }

    /**
     * Returns a list of submitted processing errors
     */
    public List<ProcessingError> processingErrors() {
        if (processingErrors == null) {
            return ImmutableList.of();
        }
        return ImmutableList.copyOf(processingErrors);
    }

    @Override
    @Nonnull
    public Iterator<Message> iterator() {
        if (getFilterOut()) {
            return Collections.emptyIterator();
        }
        return Iterators.singletonIterator(this);
    }

    @Override
    public boolean supportsFailureHandling() {
        return true;
    }

    public abstract static class Recording {
        private static Timing timing(String name, long elapsedNanos) {
            return new Timing(name, elapsedNanos);
        }

        private static Message.Counter counter(String name, int counter) {
            return new Counter(name, counter);
        }

    }

    private static class Timing extends Recording {
        private final String name;
        private final long elapsedNanos;

        Timing(String name, long elapsedNanos) {
            this.name = name;
            this.elapsedNanos = elapsedNanos;
        }

        @Override
        public String toString() {
            return name + ": " + TimeUnit.NANOSECONDS.toMicros(elapsedNanos) + "micros";
        }
    }

    private static class Counter extends Recording {
        private final String name;
        private final int counter;

        public Counter(String name, int counter) {
            this.name = name;
            this.counter = counter;
        }

        @Override
        public String toString() {
            return name + ": " + counter;
        }
    }

    // since we are on Java8 we can replace this with a method reference where needed
    @Deprecated
    public static class MessageIdFunction implements Function<Message, String> {
        @Override
        public String apply(final Message input) {
            return input.getId();
        }
    }

    /**
     * Store the specified metadata value within the message's internal metadata map.
     *
     * @param key   A globally unique string key identifier for the metadata value.
     * @param value The metadata object value.
     */
    public void setMetadata(String key, Object value) {
        Preconditions.checkArgument(StringUtils.isNotEmpty(key), "A non-empty key is required.");
        Preconditions.checkNotNull(value);
        if (metadata == null) {
            metadata = new HashMap<>();
        }
        metadata.put(key, value);
    }

    /**
     * Get the metadata value for the specified key.
     *
     * @param key The string key for the metadata entry.
     */
    @Nullable
    public Object getMetadataValue(String key) {
        if (metadata == null) {
            return null;
        }
        return metadata.get(key);
    }

    /**
     * Get the metadata value for the specified key. If not present, then return the default value.
     *
     * @param key The string key for the metadata entry.
     */
    @Nullable
    public Object getMetadataValue(String key, Object defaultValue) {
        if (metadata == null) {
            return defaultValue;
        }
        final Object value = metadata.get(key);
        return value != null ? value : defaultValue;
    }

    /**
     * Remove the metadata value for the specified key.
     *
     * @param key The string key for the metadata entry.
     */
    public void removeMetadata(String key) {
        Preconditions.checkArgument(StringUtils.isNotEmpty(key), "A non-empty key is required.");
        if (metadata == null) {
            return;
        }
        metadata.remove(key);
    }

    public static class ProcessingError {

        private final FailureCause cause;
        private final String message;
        private final String details;

        public ProcessingError(@Nonnull FailureCause cause,
                               @Nonnull String message,
                               @Nonnull String details) {
            this.cause = cause;
            this.message = message;
            this.details = details;
        }

        @Nonnull
        public FailureCause getCause() {
            return cause;
        }

        @Nonnull
        public String getMessage() {
            return message;
        }

        @Nonnull
        public String getDetails() {
            return details;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (o == null || getClass() != o.getClass()) {
                return false;
            }
            final ProcessingError that = (ProcessingError) o;
            return Objects.equal(cause, that.cause) && Objects.equal(message, that.message) && Objects.equal(details, that.details);
        }

        @Override
        public int hashCode() {
            return Objects.hashCode(cause, message, details);
        }
    }
}
