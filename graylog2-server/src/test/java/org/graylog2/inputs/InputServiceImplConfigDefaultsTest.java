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
package org.graylog2.inputs;

import com.mongodb.client.MongoCollection;
import com.mongodb.client.model.Filters;
import org.bson.Document;
import org.bson.types.ObjectId;
import org.graylog.testing.mongodb.MongoDBExtension;
import org.graylog2.database.MongoCollections;
import org.graylog2.events.ClusterEventBus;
import org.graylog2.inputs.codecs.RawCodec;
import org.graylog2.inputs.converters.ConverterFactory;
import org.graylog2.inputs.extractors.ExtractorFactory;
import org.graylog2.plugin.configuration.ConfigurationRequest;
import org.graylog2.plugin.inputs.MessageInput;
import org.graylog2.plugin.inputs.transports.Transport;
import org.graylog2.rest.models.SortOrder;
import org.graylog2.shared.SuppressForbidden;
import org.graylog2.shared.bindings.providers.ObjectMapperProvider;
import org.graylog2.shared.inputs.MessageInputFactory;
import org.joda.time.DateTime;
import org.joda.time.DateTimeZone;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.Executors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@ExtendWith(MongoDBExtension.class)
class InputServiceImplConfigDefaultsTest {
    private static final String TYPE_WITH_DEFAULTS = "org.graylog.test.InputWithDefaults";
    private static final String TYPE_WITHOUT_CONFIG = "org.graylog.test.UnknownInput";
    private static final String BROKEN_TYPE = "org.graylog.test.BrokenInput";
    private static final String NODE_ID = "cd03ee44-b2a7-cafe-babe-0000deadbeef";
    private static final String SETTING = "setting";

    private InputServiceImpl inputService;
    private MongoCollection<Document> rawCollection;

    @BeforeEach
    @SuppressForbidden("Executors#newSingleThreadExecutor() is okay for tests")
    void setUp(MongoCollections mongoCollections) {
        final MessageInputFactory messageInputFactory = mock(MessageInputFactory.class);
        when(messageInputFactory.getConfig(TYPE_WITH_DEFAULTS)).thenReturn(Optional.of(
                new MessageInput.Config(new TransportConfigWithDefaults(), new RawCodec.Config()) {}));
        when(messageInputFactory.getConfig(TYPE_WITHOUT_CONFIG)).thenReturn(Optional.empty());
        when(messageInputFactory.getConfig(BROKEN_TYPE)).thenReturn(Optional.of(
                new MessageInput.Config(new BrokenTransportConfig(), new RawCodec.Config()) {}));

        inputService = new InputServiceImpl(
                mongoCollections,
                mock(ExtractorFactory.class),
                mock(ConverterFactory.class),
                messageInputFactory,
                new ClusterEventBus("inputs-test", Executors.newSingleThreadExecutor()),
                new ObjectMapperProvider().get());
        rawCollection = mongoCollections.nonEntityCollection(InputServiceImpl.COLLECTION_NAME, Document.class);
    }

    @Test
    void newInputIsSavedWithNewInputDefaults() throws Exception {
        final String id = inputService.save(newInput(TYPE_WITH_DEFAULTS, Map.of("other", 1)));

        assertThat(persistedConfiguration(id)).containsEntry(SETTING, "new-default");
    }

    @Test
    void newInputKeepsExplicitValue() throws Exception {
        final String id = inputService.save(newInput(TYPE_WITH_DEFAULTS, Map.of(SETTING, "explicit")));

        assertThat(persistedConfiguration(id)).containsEntry(SETTING, "explicit");
    }

    @Test
    void newInputWithoutInputConfigIsNotModified() throws Exception {
        final String id = inputService.save(newInput(TYPE_WITHOUT_CONFIG, Map.of("other", 1)));

        assertThat(persistedConfiguration(id)).doesNotContainKey(SETTING);
    }

    @Test
    void savingExistingInputDoesNotApplyNewInputDefaults() throws Exception {
        final String id = insertStoredInput(TYPE_WITH_DEFAULTS);
        final Input existing = inputService.create(id, Map.of(
                MessageInput.FIELD_TYPE, TYPE_WITH_DEFAULTS,
                MessageInput.FIELD_TITLE, "renamed",
                MessageInput.FIELD_CREATOR_USER_ID, "admin",
                MessageInput.FIELD_GLOBAL, false,
                MessageInput.FIELD_NODE_ID, NODE_ID,
                MessageInput.FIELD_CONFIGURATION, persistedConfiguration(id)
        ));

        inputService.save(existing);
        assertThat(persistedConfiguration(id)).doesNotContainKey(SETTING);

        inputService.update(existing);
        assertThat(persistedConfiguration(id)).doesNotContainKey(SETTING);
    }

    @Test
    void allReadMethodsApplyStoredInputDefaults() throws Exception {
        final String id = insertStoredInput(TYPE_WITH_DEFAULTS);

        assertStoredDefault(inputService.find(id));
        assertStoredDefault(inputService.findForThisNode(NODE_ID, id));
        assertStoredDefault(inputService.findForThisNodeOrGlobal(NODE_ID, id));
        assertThat(inputService.all()).singleElement().satisfies(this::assertStoredDefault);
        assertThat(inputService.allOfThisNode(NODE_ID)).singleElement().satisfies(this::assertStoredDefault);
        assertThat(inputService.allByType(TYPE_WITH_DEFAULTS)).singleElement().satisfies(this::assertStoredDefault);
        assertThat(inputService.findByIds(Set.of(id))).singleElement().satisfies(this::assertStoredDefault);
        assertThat(inputService.paginated(Filters.empty(), input -> true, SortOrder.ASCENDING, InputImpl.FIELD_TITLE, 1, 10))
                .singleElement().satisfies(this::assertStoredDefault);
    }

    @Test
    void readsDoNotModifyPersistedInputs() throws Exception {
        final String id = insertStoredInput(TYPE_WITH_DEFAULTS);

        inputService.find(id);
        inputService.all();
        inputService.allByType(TYPE_WITH_DEFAULTS);

        assertThat(persistedConfiguration(id)).doesNotContainKey(SETTING);
    }

    @Test
    void readsOfInputsWithoutInputConfigAreNotModified() throws Exception {
        final String id = insertStoredInput(TYPE_WITHOUT_CONFIG);

        assertThat(inputService.find(id).getConfiguration()).doesNotContainKey(SETTING);
    }

    @Test
    void newInputWithBrokenNewInputDefaultsFailsWithInputType() {
        assertThatThrownBy(() -> inputService.save(newInput(BROKEN_TYPE, Map.of("other", 1))))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining(BROKEN_TYPE);
        assertThat(rawCollection.countDocuments()).isZero();
    }

    @Test
    void singleInputReadsFailForBrokenInputType() {
        final String id = insertStoredInput(BROKEN_TYPE);

        assertThatThrownBy(() -> inputService.find(id))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining(id)
                .hasMessageContaining(BROKEN_TYPE);
        assertThatThrownBy(() -> inputService.findForThisNode(NODE_ID, id)).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> inputService.findForThisNodeOrGlobal(NODE_ID, id)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void multipleInputReadsSkipDefaultsForBrokenInputType() {
        final String brokenId = insertStoredInput(BROKEN_TYPE);
        final String id = insertStoredInput(TYPE_WITH_DEFAULTS);

        assertThat(inputService.all()).extracting(Input::getId).containsExactlyInAnyOrder(brokenId, id);
        assertThat(inputService.all()).filteredOn(input -> input.getId().equals(id))
                .singleElement().satisfies(this::assertStoredDefault);
        assertThat(inputService.allOfThisNode(NODE_ID)).hasSize(2);
        assertThat(inputService.allByType(BROKEN_TYPE)).singleElement()
                .satisfies(input -> assertThat(input.getConfiguration()).isEqualTo(Map.of("other", 1)));
        assertThat(inputService.findByIds(Set.of(brokenId, id))).hasSize(2);
        assertThat(inputService.paginated(Filters.empty(), input -> true, SortOrder.ASCENDING, InputImpl.FIELD_TITLE, 1, 10))
                .hasSize(2);
    }

    private void assertStoredDefault(Input input) {
        assertThat(input.getConfiguration()).containsEntry(SETTING, "stored-default");
    }

    private String insertStoredInput(String type) {
        final ObjectId id = new ObjectId();
        rawCollection.insertOne(new Document("_id", id)
                .append(MessageInput.FIELD_TYPE, type)
                .append(MessageInput.FIELD_TITLE, "stored input")
                .append(MessageInput.FIELD_CREATOR_USER_ID, "admin")
                .append(MessageInput.FIELD_CREATED_AT, new DateTime(DateTimeZone.UTC).toDate())
                .append(MessageInput.FIELD_GLOBAL, false)
                .append(MessageInput.FIELD_NODE_ID, NODE_ID)
                .append(MessageInput.FIELD_CONFIGURATION, new Document("other", 1)));
        return id.toHexString();
    }

    private Map<String, Object> persistedConfiguration(String id) {
        final Document document = rawCollection.find(Filters.eq("_id", new ObjectId(id))).first();
        assertThat(document).isNotNull();
        return document.get(MessageInput.FIELD_CONFIGURATION, Document.class);
    }

    private static InputImpl newInput(String type, Map<String, Object> configuration) {
        return InputImpl.builder()
                .setTitle("new input")
                .setType(type)
                .setCreatorUserId("admin")
                .setGlobal(true)
                .setCreatedAt(new DateTime(DateTimeZone.UTC))
                .setConfiguration(configuration)
                .build();
    }

    private static class BrokenTransportConfig implements Transport.Config {
        @Override
        public ConfigurationRequest getRequestedConfiguration() {
            throw new IllegalStateException("broken requested configuration");
        }

        @Override
        public Map<String, Object> withNewInputDefaults(Map<String, Object> configuration) {
            throw new IllegalStateException("broken new input defaults");
        }
    }

    private static class TransportConfigWithDefaults implements Transport.Config {
        @Override
        public ConfigurationRequest getRequestedConfiguration() {
            return new ConfigurationRequest();
        }

        @Override
        public Map<String, Object> withNewInputDefaults(Map<String, Object> configuration) {
            return withDefault(configuration, "new-default");
        }

        @Override
        public Map<String, Object> withStoredInputDefaults(Map<String, Object> configuration) {
            return withDefault(configuration, "stored-default");
        }

        private static Map<String, Object> withDefault(Map<String, Object> configuration, String value) {
            if (configuration.containsKey(SETTING)) {
                return configuration;
            }
            final Map<String, Object> result = new HashMap<>(configuration);
            result.put(SETTING, value);
            return result;
        }
    }
}
