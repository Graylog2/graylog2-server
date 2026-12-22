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
package org.graylog2.commands.passwordsecret;

import org.bson.Document;
import org.graylog.testing.cluster.ClusterConfigServiceExtension;
import org.graylog.testing.mongodb.MongoDBExtension;
import org.graylog.testing.mongodb.MongoDBTestService;
import org.graylog.testing.mongodb.MongoJackExtension;
import org.graylog2.Configuration;
import org.graylog2.bootstrap.preflight.PreflightEncryptedSecret;
import org.graylog2.cluster.nodes.DataNodeClusterService;
import org.graylog2.cluster.nodes.DataNodeDto;
import org.graylog2.cluster.nodes.ServerNodeClusterService;
import org.graylog2.database.MongoCollections;
import org.graylog2.plugin.cluster.ClusterConfigService;
import org.graylog2.security.AESTools;
import org.graylog2.security.AccessTokenCipher;
import org.graylog2.security.encryption.EncryptedValue;
import org.graylog2.security.encryption.EncryptedValueService;
import org.graylog2.security.hashing.SHA1HashPasswordAlgorithm;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.security.KeyStore;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import javax.crypto.spec.SecretKeySpec;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@ExtendWith(MongoDBExtension.class)
@ExtendWith(MongoJackExtension.class)
@ExtendWith(ClusterConfigServiceExtension.class)
class PasswordSecretRotationTest {
    private static final String OLD_SECRET = "old-secret-0123456789abcdefghijklmnopqrstuvwxyz";
    private static final String NEW_SECRET = "new-secret-0123456789abcdefghijklmnopqrstuvwxyz";
    private static final String KEYSTORE_ALIAS = "key";

    private final EncryptedValueService oldValues = new EncryptedValueService(OLD_SECRET);
    private final EncryptedValueService newValues = new EncryptedValueService(NEW_SECRET);

    private MongoDBTestService mongodb;
    private ClusterConfigService clusterConfigService;
    private Configuration configuration;
    private ServerNodeClusterService serverNodes;
    private PasswordSecretRotation rotation;
    private ByteArrayOutputStream output;

    @BeforeEach
    void setUp(MongoDBTestService mongodb, MongoCollections mongoCollections, ClusterConfigService clusterConfigService) {
        this.mongodb = mongodb;
        this.clusterConfigService = clusterConfigService;
        configuration = mock(Configuration.class);
        when(configuration.getPasswordSecret()).thenReturn(NEW_SECRET);
        when(configuration.getStaleLeaderTimeout()).thenReturn(2000);
        serverNodes = new ServerNodeClusterService(mongoCollections, configuration);
        rotation = new PasswordSecretRotation(configuration, mongodb.mongoConnection(), clusterConfigService, serverNodes,
                new DataNodeClusterService(mongoCollections, configuration));
        output = new ByteArrayOutputStream();
    }

    @Test
    void reEncryptsAllValuesWithTheNewSecret() throws Exception {
        storePreflightSecret(oldValues, OLD_SECRET);
        mongodb.mongoCollection("inputs").insertOne(new Document("_id", "input")
                .append("configuration", new Document("password", toDocument(oldValues.encrypt("input-password"))))
                .append("headers", List.of(new Document("value", toDocument(oldValues.encrypt("header-value")))))
                .append("unset", toDocument(EncryptedValue.createUnset())));
        mongodb.mongoCollection("access_tokens").insertOne(new Document("_id", "token")
                .append("token", new AccessTokenCipher(OLD_SECRET).encrypt("token-value"))
                .append("token_type", 1));
        final String awsSalt = AESTools.generateNewSalt();
        mongodb.mongoCollection("cluster_config").insertOne(new Document("type", EncryptedValuesRotator.AWS_PLUGIN_CONFIG_TYPE)
                .append("payload", new Document("secret_key", AESTools.encrypt("aws-secret", OLD_SECRET, awsSalt))
                        .append("secret_key_salt", awsSalt)));
        mongodb.mongoCollection("keystores").insertOne(new Document("_id", "keystore")
                .append("keystore", toDocument(oldValues.encrypt(keystore(OLD_SECRET)))));
        final EncryptedValue contractKeystore = oldValues.encrypt(keystore(OLD_SECRET));
        mongodb.mongoCollection("contracts").insertOne(new Document("_id", "contract")
                .append("encrypted_keystore_value", contractKeystore.value())
                .append("encrypted_keystore_salt", contractKeystore.salt()));

        rotation.run(OLD_SECRET, false, false, printStream());

        final Document input = mongodb.mongoCollection("inputs").find().first();
        assertThat(decrypt(newValues, input.get("configuration", Document.class).get("password", Document.class))).isEqualTo("input-password");
        assertThat(decrypt(newValues, input.getList("headers", Document.class).getFirst().get("value", Document.class))).isEqualTo("header-value");
        assertThat(input.get("unset", Document.class)).isEqualTo(toDocument(EncryptedValue.createUnset()));

        final Document token = mongodb.mongoCollection("access_tokens").find().first();
        assertThat(new AccessTokenCipher(NEW_SECRET).decrypt(token.getString("token"))).isEqualTo("token-value");

        final Document aws = mongodb.mongoCollection("cluster_config")
                .find(new Document("type", EncryptedValuesRotator.AWS_PLUGIN_CONFIG_TYPE)).first().get("payload", Document.class);
        assertThat(AESTools.decrypt(aws.getString("secret_key"), NEW_SECRET, aws.getString("secret_key_salt"))).isEqualTo("aws-secret");

        final String keystore = decrypt(newValues, mongodb.mongoCollection("keystores").find().first().get("keystore", Document.class));
        assertThat(keystoreKey(keystore, NEW_SECRET)).isEqualTo("keystore-key".getBytes(UTF_8));

        final Document contract = mongodb.mongoCollection("contracts").find().first();
        final String contractKeystoreValue = decrypt(newValues, new Document("encrypted_value", contract.getString("encrypted_keystore_value"))
                .append("salt", contract.getString("encrypted_keystore_salt")));
        assertThat(keystoreKey(contractKeystoreValue, NEW_SECRET)).isEqualTo("keystore-key".getBytes(UTF_8));

        assertThat(newValues.decrypt(clusterConfigService.get(PreflightEncryptedSecret.class).encryptedSecret())).isEqualTo(NEW_SECRET);
        assertThat(collectionNames()).doesNotContain(RotationJournal.COLLECTION);
        assertThat(output()).contains("access_tokens: 1", "cluster_config: 1", "contracts: 1", "inputs: 2", "keystores: 1",
                "Total: 6 values in 5 documents.", "2 of them are keystores",
                "previous password_secret is correct", "every Data Node will create a new private key");
    }

    @Test
    void dryRunChangesNothing() {
        storePreflightSecret(oldValues, OLD_SECRET);
        final Document input = new Document("_id", "input").append("password", toDocument(oldValues.encrypt("input-password")));
        mongodb.mongoCollection("inputs").insertOne(input);

        rotation.run(OLD_SECRET, true, false, printStream());

        assertThat(mongodb.mongoCollection("inputs").find().first()).isEqualTo(input);
        assertThat(oldValues.decrypt(clusterConfigService.get(PreflightEncryptedSecret.class).encryptedSecret())).isEqualTo(OLD_SECRET);
        assertThat(collectionNames()).doesNotContain(RotationJournal.COLLECTION);
        assertThat(output()).contains("inputs: 1");
    }

    @Test
    void undoesTheRotationIfANodeIsStartedMeanwhile() {
        final DataNodeClusterService dataNodes = mock(DataNodeClusterService.class);
        when(dataNodes.allActive()).thenReturn(Map.of(), Map.of("datanode-1", mock(DataNodeDto.class)));
        final PasswordSecretRotation rotation = new PasswordSecretRotation(configuration, mongodb.mongoConnection(),
                clusterConfigService, serverNodes, dataNodes);
        storePreflightSecret(oldValues, OLD_SECRET);
        final Document input = new Document("_id", "input").append("password", toDocument(oldValues.encrypt("input-password")));
        mongodb.mongoCollection("inputs").insertOne(input);

        assertThatThrownBy(() -> rotation.run(OLD_SECRET, false, false, printStream()))
                .isInstanceOf(PasswordSecretRotation.RotationException.class)
                .hasMessageContaining("datanode-1");

        assertThat(mongodb.mongoCollection("inputs").find().first()).isEqualTo(input);
        assertThat(oldValues.decrypt(clusterConfigService.get(PreflightEncryptedSecret.class).encryptedSecret())).isEqualTo(OLD_SECRET);
        assertThat(collectionNames()).doesNotContain(RotationJournal.COLLECTION);
    }

    @Test
    void verifiesThatAKeystoreCopyHoldsAllEntries() throws Exception {
        final KeyStore original = loadKeystore(keystore(OLD_SECRET), OLD_SECRET);
        final byte[] copy = Base64.getDecoder().decode(keystore(NEW_SECRET));
        final KeyStore empty = KeyStore.getInstance("PKCS12");
        empty.load(null, NEW_SECRET.toCharArray());
        final ByteArrayOutputStream emptyCopy = new ByteArrayOutputStream();
        empty.store(emptyCopy, NEW_SECRET.toCharArray());

        EncryptedValuesRotator.verifyKeystoreCopy(original, OLD_SECRET, copy, NEW_SECRET);
        assertThatThrownBy(() -> EncryptedValuesRotator.verifyKeystoreCopy(original, OLD_SECRET, emptyCopy.toByteArray(), NEW_SECRET))
                .isInstanceOf(EncryptedValuesRotator.VerificationException.class);
        assertThatThrownBy(() -> EncryptedValuesRotator.verifyKeystoreCopy(original, OLD_SECRET, copy, OLD_SECRET))
                .isInstanceOf(EncryptedValuesRotator.VerificationException.class);
    }

    @Test
    void resumesAnInterruptedRotation() {
        storePreflightSecret(oldValues, OLD_SECRET);
        // "rotated" was journaled and replaced, "journaled" was journaled but not replaced before the interruption
        final Document rotatedOriginal = new Document("_id", "rotated").append("password", toDocument(oldValues.encrypt("rotated-password")));
        final Document journaledOriginal = new Document("_id", "journaled").append("password", toDocument(oldValues.encrypt("journaled-password")));
        mongodb.mongoCollection("inputs").insertMany(List.of(
                new Document("_id", "rotated").append("password", toDocument(newValues.encrypt("rotated-password"))),
                journaledOriginal,
                new Document("_id", "untouched").append("password", toDocument(oldValues.encrypt("untouched-password")))));
        mongodb.mongoCollection(RotationJournal.COLLECTION).insertMany(List.of(journalEntry(rotatedOriginal), journalEntry(journaledOriginal)));

        rotation.run(OLD_SECRET, false, false, printStream());

        for (String id : List.of("rotated", "journaled", "untouched")) {
            final Document input = mongodb.mongoCollection("inputs").find(new Document("_id", id)).first();
            assertThat(decrypt(newValues, input.get("password", Document.class))).isEqualTo(id + "-password");
        }
        assertThat(collectionNames()).doesNotContain(RotationJournal.COLLECTION);
        assertThat(output()).contains("restored 2 documents");
    }

    @Test
    void resumesAnInterruptedRotationToADifferentSecret() {
        storePreflightSecret(oldValues, OLD_SECRET);
        final EncryptedValueService otherValues = new EncryptedValueService("other-secret-0123456789abcdefghijklmnopqrstuvwxyz");
        final Document original = new Document("_id", "input").append("password", toDocument(oldValues.encrypt("input-password")));
        mongodb.mongoCollection("inputs").insertOne(new Document("_id", "input").append("password", toDocument(otherValues.encrypt("input-password"))));
        mongodb.mongoCollection(RotationJournal.COLLECTION).insertOne(journalEntry(original));

        rotation.run(OLD_SECRET, false, false, printStream());

        final Document input = mongodb.mongoCollection("inputs").find().first();
        assertThat(decrypt(newValues, input.get("password", Document.class))).isEqualTo("input-password");
    }

    @Test
    void discardsTheJournalOfAFinishedRotation() {
        // An earlier rotation from another secret to OLD_SECRET was interrupted after storing its check, before dropping its journal
        final String earlierSecret = "earlier-secret-0123456789abcdefghijklmnopqrstuvwxyz";
        final EncryptedValueService earlierValues = new EncryptedValueService(earlierSecret);
        storePreflightSecret(oldValues, OLD_SECRET);
        final Document earlierOriginal = new Document("_id", "input").append("password", toDocument(earlierValues.encrypt("input-password")));
        mongodb.mongoCollection("inputs").insertOne(new Document("_id", "input").append("password", toDocument(oldValues.encrypt("input-password"))));
        mongodb.mongoCollection(RotationJournal.COLLECTION).insertOne(journalEntry(earlierOriginal, earlierValues, earlierSecret));

        rotation.run(OLD_SECRET, false, false, printStream());

        final Document input = mongodb.mongoCollection("inputs").find().first();
        assertThat(decrypt(newValues, input.get("password", Document.class))).isEqualTo("input-password");
        assertThat(collectionNames()).doesNotContain(RotationJournal.COLLECTION);
        assertThat(output()).contains("Discarding the journal of an earlier rotation");
    }

    @Test
    void refusesAJournalOfAnotherSecretWithoutStoredCheck() {
        final String otherSecret = "other-secret-0123456789abcdefghijklmnopqrstuvwxyz";
        final EncryptedValueService otherValues = new EncryptedValueService(otherSecret);
        final Document original = new Document("_id", "input").append("password", toDocument(otherValues.encrypt("input-password")));
        mongodb.mongoCollection("inputs").insertOne(original);
        mongodb.mongoCollection(RotationJournal.COLLECTION).insertOne(journalEntry(original, otherValues, otherSecret));

        assertThatThrownBy(() -> rotation.run(OLD_SECRET, false, true, printStream()))
                .isInstanceOf(PasswordSecretRotation.RotationException.class)
                .hasMessageContaining("different previous password_secret");
        assertThat(mongodb.mongoCollection(RotationJournal.COLLECTION).countDocuments()).isEqualTo(1);
    }

    @Test
    void dryRunRefusesAnInterruptedRotation() {
        storePreflightSecret(oldValues, OLD_SECRET);
        final Document original = new Document("_id", "input").append("password", toDocument(oldValues.encrypt("input-password")));
        mongodb.mongoCollection("inputs").insertOne(original);
        mongodb.mongoCollection(RotationJournal.COLLECTION).insertOne(journalEntry(original));

        rotation.run(OLD_SECRET, true, false, printStream());

        assertThat(output()).contains("interrupted rotation was found");
        assertThat(mongodb.mongoCollection(RotationJournal.COLLECTION).countDocuments()).isEqualTo(1);
    }

    @Test
    void doesNothingIfAlreadyRotated() {
        storePreflightSecret(newValues, NEW_SECRET);
        final Document input = new Document("_id", "input").append("password", toDocument(newValues.encrypt("input-password")));
        mongodb.mongoCollection("inputs").insertOne(input);

        rotation.run(OLD_SECRET, false, false, printStream());

        assertThat(mongodb.mongoCollection("inputs").find().first()).isEqualTo(input);
        assertThat(output()).contains("Nothing to do");
    }

    @Test
    void refusesWhenDataIsEncryptedWithAnotherSecret() {
        final String otherSecret = "other-secret-0123456789abcdefghijklmnopqrstuvwxyz";
        storePreflightSecret(new EncryptedValueService(otherSecret), otherSecret);

        assertThatThrownBy(() -> rotation.run(OLD_SECRET, false, false, printStream()))
                .isInstanceOf(PasswordSecretRotation.RotationException.class)
                .hasMessageContaining("neither with the previous nor with the configured");
    }

    @Test
    void refusesMissingStoredSecretWithoutForce() {
        assertThatThrownBy(() -> rotation.run(OLD_SECRET, false, false, printStream()))
                .isInstanceOf(PasswordSecretRotation.RotationException.class)
                .hasMessageContaining("--force");

        rotation.run(OLD_SECRET, false, true, printStream());
        assertThat(newValues.decrypt(clusterConfigService.get(PreflightEncryptedSecret.class).encryptedSecret())).isEqualTo(NEW_SECRET);
    }

    @Test
    void refusesUsersWithLegacyPasswordHashesWithoutForce() {
        storePreflightSecret(oldValues, OLD_SECRET);
        mongodb.mongoCollection("users").insertOne(new Document("username", "legacy")
                .append("password", new SHA1HashPasswordAlgorithm(OLD_SECRET).hash("password")));

        assertThatThrownBy(() -> rotation.run(OLD_SECRET, false, false, printStream()))
                .isInstanceOf(PasswordSecretRotation.RotationException.class)
                .hasMessageContaining("legacy");

        rotation.run(OLD_SECRET, false, true, printStream());
        assertThat(output()).contains("WARNING", "legacy");
    }

    @Test
    void refusesPreviousSecretWithTheSameEncryptionKey() {
        storePreflightSecret(oldValues, OLD_SECRET);

        assertThatThrownBy(() -> rotation.run(NEW_SECRET + "-suffix", false, false, printStream()))
                .isInstanceOf(PasswordSecretRotation.RotationException.class)
                .hasMessageContaining("first 32 bytes");
        assertThatThrownBy(() -> rotation.run(NEW_SECRET, false, false, printStream()))
                .isInstanceOf(PasswordSecretRotation.RotationException.class)
                .hasMessageContaining("same as the previous one");
    }

    private void storePreflightSecret(EncryptedValueService values, String secret) {
        clusterConfigService.write(new PreflightEncryptedSecret(values.encrypt(secret)));
    }

    private Document journalEntry(Document original) {
        return journalEntry(original, oldValues, OLD_SECRET);
    }

    private static Document journalEntry(Document original, EncryptedValueService values, String secret) {
        return new Document("collection", "inputs")
                .append("document_id", original.get("_id"))
                .append("original", original)
                .append("secret_check", toDocument(values.encrypt(secret)));
    }

    private static Document toDocument(EncryptedValue value) {
        return new Document("encrypted_value", value.value()).append("salt", value.salt());
    }

    private static String decrypt(EncryptedValueService values, Document document) {
        return values.decrypt(EncryptedValue.builder()
                .value(document.getString("encrypted_value"))
                .salt(document.getString("salt"))
                .isKeepValue(false)
                .isDeleteValue(false)
                .build());
    }

    private static String keystore(String password) throws Exception {
        final KeyStore keystore = KeyStore.getInstance("PKCS12");
        keystore.load(null, password.toCharArray());
        keystore.setEntry(KEYSTORE_ALIAS, new KeyStore.SecretKeyEntry(new SecretKeySpec("keystore-key".getBytes(UTF_8), "AES")),
                new KeyStore.PasswordProtection(password.toCharArray()));
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            keystore.store(out, password.toCharArray());
            return Base64.getEncoder().encodeToString(out.toByteArray());
        }
    }

    private static KeyStore loadKeystore(String keystoreBase64, String password) throws Exception {
        final KeyStore keystore = KeyStore.getInstance("PKCS12");
        try (ByteArrayInputStream in = new ByteArrayInputStream(Base64.getDecoder().decode(keystoreBase64))) {
            keystore.load(in, password.toCharArray());
        }
        return keystore;
    }

    private static byte[] keystoreKey(String keystoreBase64, String password) throws Exception {
        final KeyStore keystore = KeyStore.getInstance("PKCS12");
        try (ByteArrayInputStream in = new ByteArrayInputStream(Base64.getDecoder().decode(keystoreBase64))) {
            keystore.load(in, password.toCharArray());
        }
        return keystore.getKey(KEYSTORE_ALIAS, password.toCharArray()).getEncoded();
    }

    private List<String> collectionNames() {
        return mongodb.mongoDatabase().listCollectionNames().into(new ArrayList<>());
    }

    private PrintStream printStream() {
        return new PrintStream(output, true, UTF_8);
    }

    private String output() {
        return output.toString(UTF_8);
    }
}
