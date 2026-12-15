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

import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoCursor;
import com.mongodb.client.MongoDatabase;
import com.mongodb.client.model.Filters;
import com.mongodb.client.model.Updates;
import jakarta.inject.Inject;
import org.bson.Document;
import org.bson.RawBsonDocument;
import org.bson.types.ObjectId;
import org.graylog2.Configuration;
import org.graylog2.bootstrap.preflight.PreflightEncryptedSecret;
import org.graylog2.cluster.nodes.DataNodeClusterService;
import org.graylog2.cluster.nodes.ServerNodeClusterService;
import org.graylog2.database.MongoConnection;
import org.graylog2.plugin.cluster.ClusterConfigService;
import org.graylog2.security.encryption.EncryptedValue;
import org.graylog2.security.encryption.EncryptedValueService;
import org.graylog2.security.hashing.SHA1HashPasswordAlgorithm;
import org.graylog2.users.UserImpl;

import java.io.PrintStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.graylog2.commands.passwordsecret.PasswordSecretRotator.ENCRYPTED_VALUE_FIELD;
import static org.graylog2.commands.passwordsecret.PasswordSecretRotator.SALT_FIELD;
import static org.graylog2.shared.utilities.StringUtils.f;

/**
 * Re-encrypts everything in MongoDB that is encrypted with the previous password_secret with the configured one,
 * while all nodes of the cluster are stopped. The new secret is configured first, so the data is encrypted with exactly
 * the value the nodes load.
 * <p>
 * Decrypting with a wrong secret doesn't reliably fail, so the encryption of a value can't be checked to see whether
 * it has been rotated already. Instead, every document is recorded in a journal collection, with its original
 * content, before it is changed. An interrupted rotation is resumed by running it again with the same secrets:
 * documents not marked as done are restored from the journal and rotated again. The {@link PreflightEncryptedSecret},
 * which every node checks at startup, is replaced last and the journal is dropped after that.
 */
public class PasswordSecretRotation {
    static final String JOURNAL_COLLECTION = "password_secret_rotation_journal";
    private static final String JOURNAL_META_ID = "meta";
    private static final String JOURNAL_NEW_SECRET_CHECK = "new_secret_check";
    private static final String JOURNAL_COLLECTION_FIELD = "collection";
    private static final String JOURNAL_DOCUMENT_ID_FIELD = "document_id";
    private static final String JOURNAL_ORIGINAL_FIELD = "original";
    private static final String JOURNAL_DONE_FIELD = "done";
    private static final String ID_FIELD = "_id";
    // AESTools uses at most the first 32 bytes of the secret as the AES key of encrypted values
    private static final int AES_KEY_BYTES = 32;

    private final String newSecret;
    private final MongoDatabase database;
    private final ClusterConfigService clusterConfigService;
    private final ServerNodeClusterService serverNodes;
    private final DataNodeClusterService dataNodes;

    public static class RotationException extends RuntimeException {
        public RotationException(String message) {
            super(message);
        }
    }

    @Inject
    public PasswordSecretRotation(Configuration configuration,
                                  MongoConnection mongoConnection,
                                  ClusterConfigService clusterConfigService,
                                  ServerNodeClusterService serverNodes,
                                  DataNodeClusterService dataNodes) {
        this.newSecret = configuration.getPasswordSecret();
        this.database = mongoConnection.getMongoDatabase();
        this.clusterConfigService = clusterConfigService;
        this.serverNodes = serverNodes;
        this.dataNodes = dataNodes;
    }

    /**
     * @param previousSecret the previous password_secret, which the data is currently encrypted with
     * @param dryRun    only report what would be rotated, change nothing
     * @param force     rotate even if users with legacy SHA-1 password hashes exist, which can't log in afterwards,
     *                  or the stored password_secret check value is missing
     * @param out       where to print the progress and the result
     */
    public void run(String previousSecret, boolean dryRun, boolean force, PrintStream out) {
        final String oldSecret = previousSecret.trim();
        validateSecrets(oldSecret);
        checkNoActiveNodes();

        final EncryptedValueService oldValues = new EncryptedValueService(oldSecret);
        final EncryptedValueService newValues = new EncryptedValueService(newSecret);
        final MongoCollection<Document> journal = database.getCollection(JOURNAL_COLLECTION);

        if (!checkStoredSecret(oldValues, oldSecret, newValues, force, out)) {
            out.println("The data is already encrypted with the configured password_secret. Nothing to do.");
            if (!dryRun) {
                journal.drop();
            }
            return;
        }
        checkLegacyPasswordHashes(oldSecret, force, out);

        final Map<String, Set<Object>> doneDocuments = prepareJournal(journal, newValues, dryRun, out);
        if (doneDocuments == null) {
            return;
        }

        final PasswordSecretRotator rotator = new PasswordSecretRotator(oldSecret, newSecret);
        final Map<String, Integer> rotatedValues = new TreeMap<>();
        final List<String> problems = new ArrayList<>();
        for (String collectionName : collectionNames()) {
            final Set<Object> done = doneDocuments.computeIfAbsent(collectionName, name -> new HashSet<>());
            final MongoCollection<Document> collection = database.getCollection(collectionName);
            try (MongoCursor<Document> documents = collection.find().iterator()) {
                while (documents.hasNext()) {
                    final Document document = documents.next();
                    final Object id = document.get(ID_FIELD);
                    // A collection scan can return a document a second time after it has been changed
                    if (!done.add(id)) {
                        continue;
                    }
                    final RawBsonDocument original = new RawBsonDocument(document, collection.getCodecRegistry().get(Document.class));
                    final PasswordSecretRotator.Outcome outcome = rotator.rotate(collectionName, document);
                    problems.addAll(outcome.problems());
                    if (outcome.rotatedValues() > 0) {
                        rotatedValues.merge(collectionName, outcome.rotatedValues(), Integer::sum);
                        if (!dryRun) {
                            replaceWithJournal(journal, collection, collectionName, id, original, document);
                        }
                    }
                }
            }
        }

        report(rotatedValues, problems, dryRun, out);
        if (!dryRun) {
            clusterConfigService.write(new PreflightEncryptedSecret(newValues.encrypt(newSecret)));
            journal.drop();
            out.println("Done. Make sure every Graylog server and Data Node is configured with the new password_secret before starting it.");
        }
    }

    private void validateSecrets(String oldSecret) {
        if (oldSecret.isEmpty()) {
            throw new RotationException("The previous password_secret is empty.");
        }
        if (newSecret.equals(oldSecret)) {
            throw new RotationException("The configured password_secret is the same as the previous one.");
        }
        final byte[] oldBytes = oldSecret.getBytes(UTF_8);
        final byte[] newBytes = newSecret.getBytes(UTF_8);
        if (oldBytes.length >= AES_KEY_BYTES && newBytes.length >= AES_KEY_BYTES
                && Arrays.equals(oldBytes, 0, AES_KEY_BYTES, newBytes, 0, AES_KEY_BYTES)) {
            throw new RotationException(f("The configured password_secret must differ from the previous one in its first %d bytes, "
                    + "only these are used to encrypt values.", AES_KEY_BYTES));
        }
    }

    private void checkNoActiveNodes() {
        final Set<String> activeNodes = new HashSet<>(serverNodes.allActive().keySet());
        activeNodes.addAll(dataNodes.allActive().keySet());
        if (!activeNodes.isEmpty()) {
            throw new RotationException(f("All Graylog servers and Data Nodes must be stopped. These nodes are still running: %s",
                    String.join(", ", activeNodes)));
        }
    }

    /**
     * @return false if the stored check value already holds the new secret, i.e. the rotation has been done before
     */
    private boolean checkStoredSecret(EncryptedValueService oldValues, String oldSecret, EncryptedValueService newValues,
                                      boolean force, PrintStream out) {
        final PreflightEncryptedSecret stored = clusterConfigService.get(PreflightEncryptedSecret.class);
        if (stored == null) {
            if (!force) {
                throw new RotationException("The stored password_secret check value is missing, so the previous password_secret "
                        + "can't be verified. Make sure it is the one the data is encrypted with and run again with --force.");
            }
            out.println("WARNING: The stored password_secret check value is missing, the previous password_secret is not verified.");
            return true;
        }
        if (holdsSecret(oldValues, stored.encryptedSecret(), oldSecret)) {
            return true;
        }
        if (holdsSecret(newValues, stored.encryptedSecret(), newSecret)) {
            return false;
        }
        throw new RotationException("The data is encrypted neither with the previous nor with the configured password_secret.");
    }

    /**
     * Checks whether the encrypted value holds the given secret, encrypted with it. Unlike {@link EncryptedValueService#decrypt},
     * this doesn't log an error if it is encrypted with a different secret.
     */
    private static boolean holdsSecret(EncryptedValueService values, EncryptedValue encryptedValue, String secret) {
        try {
            return secret.equals(values.tryDecrypt(encryptedValue));
        } catch (Exception e) {
            return false;
        }
    }

    private void checkLegacyPasswordHashes(String oldSecret, boolean force, PrintStream out) {
        final SHA1HashPasswordAlgorithm sha1 = new SHA1HashPasswordAlgorithm(oldSecret);
        final List<String> usernames = new ArrayList<>();
        for (Document user : database.getCollection(UserImpl.COLLECTION_NAME).find()) {
            if (user.get(UserImpl.PASSWORD) instanceof String password && sha1.supports(password)) {
                usernames.add(user.getString(UserImpl.USERNAME));
            }
        }
        if (usernames.isEmpty()) {
            return;
        }
        final String message = f("These users have a legacy SHA-1 password hash, which depends on the password_secret "
                + "and can't be converted. They can't log in after the rotation until their password is reset: %s", String.join(", ", usernames));
        if (!force) {
            throw new RotationException(f("%s%nRun again with --force to rotate anyway.", message));
        }
        out.println(f("WARNING: %s", message));
    }

    /**
     * Starts a new journal, or resumes an interrupted rotation by restoring the documents it didn't finish.
     *
     * @return the IDs of documents already rotated, per collection, or null if a dry run found an interrupted rotation
     */
    private Map<String, Set<Object>> prepareJournal(MongoCollection<Document> journal, EncryptedValueService newValues,
                                                    boolean dryRun, PrintStream out) {
        final Map<String, Set<Object>> doneDocuments = new HashMap<>();
        final Document meta = journal.find(Filters.eq(ID_FIELD, JOURNAL_META_ID)).first();
        if (meta == null) {
            if (!dryRun) {
                final EncryptedValue check = newValues.encrypt(newSecret);
                journal.insertOne(new Document(ID_FIELD, JOURNAL_META_ID)
                        .append(JOURNAL_NEW_SECRET_CHECK, new Document(ENCRYPTED_VALUE_FIELD, check.value()).append(SALT_FIELD, check.salt())));
            }
            return doneDocuments;
        }

        final Document check = meta.get(JOURNAL_NEW_SECRET_CHECK, Document.class);
        final EncryptedValue journalSecret = EncryptedValue.builder()
                .value(check.getString(ENCRYPTED_VALUE_FIELD))
                .salt(check.getString(SALT_FIELD))
                .isKeepValue(false)
                .isDeleteValue(false)
                .build();
        if (!holdsSecret(newValues, journalSecret, newSecret)) {
            throw new RotationException(f("An interrupted rotation to a different password_secret was found in the collection %s. "
                    + "Configure the password_secret of that rotation and run again to finish it.", JOURNAL_COLLECTION));
        }
        if (dryRun) {
            out.println("An interrupted rotation was found. Run without --dry-run to finish it.");
            return null;
        }

        int restored = 0;
        for (Document entry : journal.find(Filters.ne(ID_FIELD, JOURNAL_META_ID))) {
            final String collectionName = entry.getString(JOURNAL_COLLECTION_FIELD);
            final Object documentId = entry.get(JOURNAL_DOCUMENT_ID_FIELD);
            if (entry.getBoolean(JOURNAL_DONE_FIELD, false)) {
                doneDocuments.computeIfAbsent(collectionName, name -> new HashSet<>()).add(documentId);
            } else {
                database.getCollection(collectionName)
                        .replaceOne(Filters.eq(ID_FIELD, documentId), entry.get(JOURNAL_ORIGINAL_FIELD, Document.class));
                journal.deleteOne(Filters.eq(ID_FIELD, entry.getObjectId(ID_FIELD)));
                restored++;
            }
        }
        out.println(f("Resuming an interrupted rotation, restored %d unfinished documents.", restored));
        return doneDocuments;
    }

    private static void replaceWithJournal(MongoCollection<Document> journal, MongoCollection<Document> collection,
                                           String collectionName, Object id, RawBsonDocument original, Document rotated) {
        final ObjectId entryId = new ObjectId();
        journal.insertOne(new Document(ID_FIELD, entryId)
                .append(JOURNAL_COLLECTION_FIELD, collectionName)
                .append(JOURNAL_DOCUMENT_ID_FIELD, id)
                .append(JOURNAL_ORIGINAL_FIELD, original)
                .append(JOURNAL_DONE_FIELD, false));
        collection.replaceOne(Filters.eq(ID_FIELD, id), rotated);
        journal.updateOne(Filters.eq(ID_FIELD, entryId), Updates.set(JOURNAL_DONE_FIELD, true));
    }

    private List<String> collectionNames() {
        final List<String> names = new ArrayList<>();
        for (Document collection : database.listCollections().filter(Filters.eq("type", "collection"))) {
            final String name = collection.getString("name");
            if (!name.startsWith("system.") && !JOURNAL_COLLECTION.equals(name)) {
                names.add(name);
            }
        }
        return names;
    }

    private static void report(Map<String, Integer> rotatedValues, List<String> problems, boolean dryRun, PrintStream out) {
        out.println(dryRun ? "Values that would be re-encrypted:" : "Re-encrypted values:");
        if (rotatedValues.isEmpty()) {
            out.println("  none");
        }
        rotatedValues.forEach((collection, count) -> out.println(f("  %s: %d", collection, count)));
        if (!problems.isEmpty()) {
            out.println("WARNING: These values can't be decrypted with the configured password_secret and are left unchanged:");
            problems.forEach(problem -> out.println(f("  %s", problem)));
        }
    }
}
