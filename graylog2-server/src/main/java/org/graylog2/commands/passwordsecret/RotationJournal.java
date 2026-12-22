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
import com.mongodb.client.MongoDatabase;
import com.mongodb.client.model.Filters;
import org.bson.Document;
import org.bson.RawBsonDocument;
import org.graylog2.bootstrap.preflight.PreflightEncryptedSecret;
import org.graylog2.security.encryption.EncryptedValue;
import org.graylog2.security.encryption.EncryptedValueService;

/**
 * Originals of the documents changed by a password_secret rotation, so an interrupted rotation can be undone and
 * started over. Decrypting with a wrong secret doesn't reliably fail, so without the originals there would be no
 * way to tell which values have been rotated already.
 * <p>
 * Every original is recorded before its document is replaced. The journal is dropped only after all originals have
 * been restored or the rotation has finished, so an interruption at any point can be handled by restoring again.
 * <p>
 * Every entry also holds a check of the previous secret, which its original is encrypted with. A rotation that was
 * interrupted after it had stored the check of its new secret, but before it dropped the journal, has finished: its
 * journal holds a different secret than the previous one of the next rotation, and must not be restored.
 */
class RotationJournal {
    static final String COLLECTION = "password_secret_rotation_journal";
    private static final String COLLECTION_FIELD = "collection";
    private static final String DOCUMENT_ID_FIELD = "document_id";
    private static final String ORIGINAL_FIELD = "original";
    private static final String SECRET_CHECK_FIELD = "secret_check";
    private static final String ENCRYPTED_VALUE_FIELD = "encrypted_value";
    private static final String SALT_FIELD = "salt";
    private static final String ID_FIELD = "_id";

    private final MongoDatabase database;
    private final MongoCollection<Document> journal;
    private final String previousSecret;
    private final Document secretCheck;

    RotationJournal(MongoDatabase database, String previousSecret) {
        this.database = database;
        this.journal = database.getCollection(COLLECTION);
        this.previousSecret = previousSecret;
        final EncryptedValue check = new EncryptedValueService(previousSecret).encrypt(previousSecret);
        this.secretCheck = new Document(ENCRYPTED_VALUE_FIELD, check.value()).append(SALT_FIELD, check.salt());
    }

    boolean isEmpty() {
        return journal.countDocuments() == 0;
    }

    /**
     * @return true if the originals are encrypted with the previous secret, false if the journal belongs to a
     * rotation from another secret
     */
    boolean holdsPreviousSecret() {
        final Document entry = journal.find().first();
        if (entry == null || !(entry.get(SECRET_CHECK_FIELD) instanceof Document check)) {
            return false;
        }
        final EncryptedValue encryptedSecret = EncryptedValue.builder()
                .value(check.getString(ENCRYPTED_VALUE_FIELD))
                .salt(check.getString(SALT_FIELD))
                .isKeepValue(false)
                .isDeleteValue(false)
                .build();
        return new PreflightEncryptedSecret(encryptedSecret).holdsSecret(previousSecret);
    }

    /**
     * Records the original of the document first, then replaces it with the rotated one.
     */
    void replace(MongoCollection<Document> collection, Object id, RawBsonDocument original, Document rotated) {
        journal.insertOne(new Document(COLLECTION_FIELD, collection.getNamespace().getCollectionName())
                .append(DOCUMENT_ID_FIELD, id)
                .append(ORIGINAL_FIELD, original)
                .append(SECRET_CHECK_FIELD, secretCheck));
        collection.replaceOne(Filters.eq(ID_FIELD, id), rotated);
    }

    /**
     * Puts all recorded originals back and drops the journal.
     *
     * @return the number of restored documents
     */
    int restore() {
        int restored = 0;
        for (Document entry : journal.find()) {
            database.getCollection(entry.getString(COLLECTION_FIELD))
                    .replaceOne(Filters.eq(ID_FIELD, entry.get(DOCUMENT_ID_FIELD)), entry.get(ORIGINAL_FIELD, Document.class));
            restored++;
        }
        drop();
        return restored;
    }

    void drop() {
        journal.drop();
    }
}
