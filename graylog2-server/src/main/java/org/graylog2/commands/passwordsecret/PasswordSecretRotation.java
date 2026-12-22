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

import com.mongodb.WriteConcern;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoCursor;
import com.mongodb.client.MongoDatabase;
import com.mongodb.client.model.Filters;
import jakarta.inject.Inject;
import org.bson.Document;
import org.bson.RawBsonDocument;
import org.graylog2.Configuration;
import org.graylog2.bootstrap.preflight.PreflightEncryptedSecret;
import org.graylog2.cluster.nodes.DataNodeClusterService;
import org.graylog2.cluster.nodes.ServerNodeClusterService;
import org.graylog2.database.MongoConnection;
import org.graylog2.plugin.cluster.ClusterConfigService;
import org.graylog2.security.encryption.EncryptedValueService;
import org.graylog2.security.hashing.SHA1HashPasswordAlgorithm;
import org.graylog2.users.UserImpl;

import java.io.PrintStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.graylog2.shared.utilities.StringUtils.f;

/**
 * Re-encrypts everything in MongoDB that is encrypted with the previous password_secret with the configured one,
 * while all nodes of the cluster are stopped. The new secret is configured first, so the data is encrypted with exactly
 * the value the nodes load.
 * <p>
 * Every changed document is recorded in a {@link RotationJournal}. When run again after an interruption, the journal
 * is restored first, so everything is encrypted with the previous secret again, and the rotation starts over. The
 * {@link PreflightEncryptedSecret}, which every node checks at startup, is replaced last and the journal is dropped
 * after that.
 */
public class PasswordSecretRotation {
    private static final String ID_FIELD = "_id";
    // AESTools uses at most the first 32 bytes of the secret as the AES key of encrypted values
    private static final int AES_KEY_BYTES = 32;

    private final String newSecret;
    private final MongoDatabase database;
    private final ClusterConfigService clusterConfigService;
    private final ServerNodeClusterService serverNodes;
    private final DataNodeClusterService dataNodes;

    /**
     * @param rotatedValues    number of re-encrypted values per collection
     * @param rotatedDocuments number of documents with re-encrypted values
     * @param rotatedKeystores number of re-encrypted values that are keystores
     * @param problems         values that couldn't be decrypted with the previous secret and were left unchanged
     */
    private record Summary(Map<String, Integer> rotatedValues, int rotatedDocuments, int rotatedKeystores,
                           List<String> problems) {
        int totalValues() {
            return rotatedValues.values().stream().mapToInt(Integer::intValue).sum();
        }
    }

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
        // A journal entry acknowledged only by the primary could be lost in a failover while the replacement it
        // protects survives, so all writes of the rotation, the journal's drop included, wait for the majority
        this.database = mongoConnection.getMongoDatabase().withWriteConcern(WriteConcern.MAJORITY);
        this.clusterConfigService = clusterConfigService;
        this.serverNodes = serverNodes;
        this.dataNodes = dataNodes;
    }

    /**
     * @param previousSecret the previous password_secret, which the data is currently encrypted with
     * @param dryRun    only report what would be rotated, change nothing
     * @param force     rotate even if users with legacy SHA-1 password hashes exist, which can't log in afterwards,
     *                  or the previous secret can't be verified, because Graylog hasn't stored a check of the
     *                  password_secret yet
     * @param out       where to print the progress and the result
     */
    public void run(String previousSecret, boolean dryRun, boolean force, PrintStream out) {
        final String oldSecret = previousSecret.trim();
        validateSecrets(oldSecret);
        checkNoActiveNodes();

        final RotationJournal journal = new RotationJournal(database, oldSecret);

        if (!checkStoredSecret(oldSecret, force, out)) {
            out.println("The data is already encrypted with the configured password_secret. Nothing to do.");
            if (!dryRun) {
                journal.drop();
            }
            return;
        }
        checkLegacyPasswordHashes(oldSecret, force, out);

        if (!restoreInterruptedRotation(journal, dryRun, out)) {
            return;
        }

        final Summary summary;
        try {
            summary = rotateAll(new EncryptedValuesRotator(oldSecret, newSecret), journal, dryRun);
        } catch (EncryptedValuesRotator.VerificationException e) {
            throw abort(journal, dryRun, f("%s. Nothing was changed, report this as a bug.", e.getMessage()));
        }

        // A node started meanwhile could have written values encrypted with the previous secret
        final Set<String> startedNodes = activeNodes();
        if (!startedNodes.isEmpty()) {
            throw abort(journal, dryRun, f("These nodes were started during the rotation: %s. Nothing was changed. Stop them "
                    + "and run the command again.", String.join(", ", startedNodes)));
        }

        report(summary, dryRun, out);
        out.println("On its next start, every Data Node will create a new private key and request a new certificate, "
                + "also under the manual renewal policy.");
        if (!dryRun) {
            clusterConfigService.write(new PreflightEncryptedSecret(new EncryptedValueService(newSecret).encrypt(newSecret)));
            journal.drop();
            out.println("Done. Make sure every Graylog server and Data Node is configured with the new password_secret before starting it.");
        }
    }

    /**
     * Re-encrypts the documents of all collections, each one recorded in the journal first unless it's a dry run.
     */
    private Summary rotateAll(EncryptedValuesRotator rotator, RotationJournal journal, boolean dryRun) {
        final Map<String, Integer> rotatedValues = new TreeMap<>();
        final List<String> problems = new ArrayList<>();
        int rotatedDocuments = 0;
        int rotatedKeystores = 0;
        for (String collectionName : collectionNames()) {
            // A collection scan can return a document a second time after it has been changed
            final Set<Object> rotatedIds = new HashSet<>();
            final MongoCollection<Document> collection = database.getCollection(collectionName);
            try (MongoCursor<Document> documents = collection.find().iterator()) {
                while (documents.hasNext()) {
                    final Document document = documents.next();
                    final Object id = document.get(ID_FIELD);
                    if (rotatedIds.contains(id)) {
                        continue;
                    }
                    final RawBsonDocument original = new RawBsonDocument(document, collection.getCodecRegistry().get(Document.class));
                    final EncryptedValuesRotator.Outcome outcome = rotator.rotate(collectionName, document);
                    problems.addAll(outcome.problems());
                    if (outcome.rotatedValues() > 0) {
                        rotatedIds.add(id);
                        rotatedDocuments++;
                        rotatedKeystores += outcome.rotatedKeystores();
                        rotatedValues.merge(collectionName, outcome.rotatedValues(), Integer::sum);
                        if (!dryRun) {
                            journal.replace(collection, id, original, document);
                        }
                    }
                }
            }
        }
        return new Summary(rotatedValues, rotatedDocuments, rotatedKeystores, problems);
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

    /**
     * Puts back the originals of all documents changed so far.
     */
    private static RotationException abort(RotationJournal journal, boolean dryRun, String message) {
        if (!dryRun) {
            journal.restore();
        }
        return new RotationException(message);
    }

    private Set<String> activeNodes() {
        final Set<String> activeNodes = new HashSet<>(serverNodes.allActive().keySet());
        activeNodes.addAll(dataNodes.allActive().keySet());
        return activeNodes;
    }

    private void checkNoActiveNodes() {
        final Set<String> activeNodes = activeNodes();
        if (!activeNodes.isEmpty()) {
            throw new RotationException(f("All Graylog servers and Data Nodes must be stopped. These nodes are still running: %s",
                    String.join(", ", activeNodes)));
        }
    }

    /**
     * @return false if the stored check value already holds the new secret, i.e. the rotation has been done before
     */
    private boolean checkStoredSecret(String oldSecret, boolean force, PrintStream out) {
        final PreflightEncryptedSecret stored = clusterConfigService.get(PreflightEncryptedSecret.class);
        if (stored == null) {
            if (!force) {
                throw new RotationException("Graylog hasn't stored a check of the password_secret yet, so the previous "
                        + "password_secret can't be verified. Make sure it is the one the data is encrypted with and run "
                        + "again with --force.");
            }
            out.println("WARNING: Graylog hasn't stored a check of the password_secret yet, the previous password_secret "
                    + "is not verified.");
            return true;
        }
        if (stored.holdsSecret(oldSecret)) {
            out.println("The previous password_secret is correct, the data is encrypted with it.");
            return true;
        }
        if (stored.holdsSecret(newSecret)) {
            return false;
        }
        throw new RotationException("The data is encrypted neither with the previous nor with the configured password_secret.");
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
                + "and can't be converted. They can't log in after the rotation until an administrator resets their password: %s%n"
                + "The root user from the configuration file can always log in to do it.", String.join(", ", usernames));
        if (!force) {
            throw new RotationException(f("%s%nRun again with --force to rotate anyway.", message));
        }
        out.println(f("WARNING: %s", message));
    }

    /**
     * Restores all documents changed by an interrupted rotation, so everything is encrypted with the previous secret
     * again and the rotation can start over. Discards the journal of an earlier rotation to the previous secret, which
     * finished but was interrupted before dropping its journal.
     *
     * @return false if a dry run found an interrupted rotation, which can't be reported correctly
     */
    private boolean restoreInterruptedRotation(RotationJournal journal, boolean dryRun, PrintStream out) {
        if (journal.isEmpty()) {
            return true;
        }
        if (!journal.holdsPreviousSecret()) {
            // Only a verified previous secret proves that the rotation of the journal has finished
            if (clusterConfigService.get(PreflightEncryptedSecret.class) == null) {
                throw new RotationException("An interrupted rotation from a different previous password_secret was found. "
                        + "Run again with the previous password_secret it was started with.");
            }
            out.println("Discarding the journal of an earlier rotation, which has finished.");
            if (!dryRun) {
                journal.drop();
            }
            return true;
        }
        if (dryRun) {
            out.println("An interrupted rotation was found. Run without --dry-run to finish it.");
            return false;
        }
        out.println(f("Resuming an interrupted rotation, restored %d documents.", journal.restore()));
        return true;
    }

    private List<String> collectionNames() {
        final List<String> names = new ArrayList<>();
        for (Document collection : database.listCollections().filter(Filters.eq("type", "collection"))) {
            final String name = collection.getString("name");
            if (!name.startsWith("system.") && !RotationJournal.COLLECTION.equals(name)) {
                names.add(name);
            }
        }
        return names;
    }

    private static void report(Summary summary, boolean dryRun, PrintStream out) {
        out.println(dryRun ? "Values that would be re-encrypted:" : "Re-encrypted values:");
        if (summary.rotatedValues().isEmpty()) {
            out.println("  none");
        }
        summary.rotatedValues().forEach((collection, count) -> out.println(f("  %s: %d", collection, count)));
        out.println(f("Total: %d values in %d documents.", summary.totalValues(), summary.rotatedDocuments()));
        if (summary.rotatedKeystores() > 0) {
            out.println(f("%d of them are keystores, which are protected with the new password_secret as well.",
                    summary.rotatedKeystores()));
        }
        if (!summary.problems().isEmpty()) {
            out.println("WARNING: These values can't be decrypted with the previous password_secret and are left unchanged:");
            summary.problems().forEach(problem -> out.println(f("  %s", problem)));
        }
    }
}
