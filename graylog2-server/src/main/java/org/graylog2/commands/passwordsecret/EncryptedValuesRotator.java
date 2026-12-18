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
import org.graylog.aws.config.AWSPluginConfiguration;
import org.graylog.security.certutil.keystore.storage.KeystoreUtils;
import org.graylog2.bootstrap.preflight.PreflightEncryptedSecret;
import org.graylog2.security.AESTools;
import org.graylog2.security.AccessTokenCipher;
import org.graylog2.security.AccessTokenImpl;
import org.graylog2.security.encryption.EncryptedValue;
import org.graylog2.security.encryption.EncryptedValueService;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.security.GeneralSecurityException;
import java.security.KeyStore;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.graylog.security.certutil.CertConstants.PKCS12;
import static org.graylog2.shared.utilities.StringUtils.f;

/**
 * Re-encrypts all values of a single MongoDB document that are encrypted with the password_secret:
 * <ul>
 *     <li>every {@link EncryptedValue}, found by its database shape {@code {encrypted_value, salt}}, wherever it is
 *     nested. If its plain value is a PKCS12 keystore protected by the password_secret, like the CA keystore, the
 *     keystore is protected with the new secret as well</li>
 *     <li>access tokens, encrypted by the {@link AccessTokenCipher}</li>
 *     <li>the legacy AWS plugin configuration, encrypted with {@link AESTools} directly</li>
 *     <li>the drawdown license contract keystore of the enterprise plugin, stored as separate value and salt fields.
 *     Like the CA keystore, the keystore itself is protected by the password_secret as well</li>
 * </ul>
 * The {@link PreflightEncryptedSecret} is skipped, it holds the secret itself and is replaced at the end of the rotation.
 * <p>
 * Decrypting with a wrong secret doesn't reliably fail (see {@link AESTools#tryDecrypt}), so the caller has to make
 * sure that each document is passed here only once.
 */
class EncryptedValuesRotator {
    static final String ENCRYPTED_VALUE_FIELD = "encrypted_value";
    static final String SALT_FIELD = "salt";

    static final String CLUSTER_CONFIG_COLLECTION = "cluster_config";
    static final String CLUSTER_CONFIG_TYPE_FIELD = "type";
    static final String CLUSTER_CONFIG_PAYLOAD_FIELD = "payload";
    static final String PREFLIGHT_SECRET_TYPE = PreflightEncryptedSecret.class.getCanonicalName();
    static final String AWS_PLUGIN_CONFIG_TYPE = AWSPluginConfiguration.class.getCanonicalName();
    static final String AWS_SECRET_KEY_FIELD = "secret_key";
    static final String AWS_SECRET_KEY_SALT_FIELD = "secret_key_salt";
    // The enterprise plugin's ContractDbService and ContractDto, not available here
    static final String CONTRACTS_COLLECTION = "contracts";
    static final String CONTRACT_KEYSTORE_VALUE_FIELD = "encrypted_keystore_value";
    static final String CONTRACT_KEYSTORE_SALT_FIELD = "encrypted_keystore_salt";

    private final String oldSecret;
    private final String newSecret;
    private final EncryptedValueService oldValues;
    private final EncryptedValueService newValues;
    private final AccessTokenCipher oldTokens;
    private final AccessTokenCipher newTokens;

    /**
     * @param rotatedValues    number of values re-encrypted in the document
     * @param rotatedKeystores number of those values that are keystores, protected with the new secret as well
     * @param problems      values that couldn't be decrypted with the old secret and were left unchanged
     */
    record Outcome(int rotatedValues, int rotatedKeystores, List<String> problems) {}

    EncryptedValuesRotator(String oldSecret, String newSecret) {
        this.oldSecret = oldSecret;
        this.newSecret = newSecret;
        this.oldValues = new EncryptedValueService(oldSecret);
        this.newValues = new EncryptedValueService(newSecret);
        this.oldTokens = new AccessTokenCipher(oldSecret);
        this.newTokens = new AccessTokenCipher(newSecret);
    }

    /**
     * Re-encrypts the values of the given document in place.
     */
    Outcome rotate(String collection, Document document) {
        final OutcomeBuilder outcome = new OutcomeBuilder(f("%s %s", collection, document.get("_id")));
        if (CLUSTER_CONFIG_COLLECTION.equals(collection)) {
            final Object type = document.get(CLUSTER_CONFIG_TYPE_FIELD);
            if (PREFLIGHT_SECRET_TYPE.equals(type)) {
                return outcome.build();
            }
            if (AWS_PLUGIN_CONFIG_TYPE.equals(type) && document.get(CLUSTER_CONFIG_PAYLOAD_FIELD) instanceof Document payload) {
                rotateAwsSecretKey(payload, outcome);
            }
        }
        if (AccessTokenImpl.COLLECTION_NAME.equals(collection)) {
            rotateAccessToken(document, outcome);
        }
        if (CONTRACTS_COLLECTION.equals(collection)) {
            rotateContractKeystore(document, outcome);
        }
        rotateEncryptedValues(document, "", outcome);
        return outcome.build();
    }

    private void rotateEncryptedValues(Object node, String path, OutcomeBuilder outcome) {
        if (node instanceof Document document) {
            if (isEncryptedValue(document)) {
                rotateEncryptedValue(document, path, outcome);
                return;
            }
            for (Map.Entry<String, Object> entry : document.entrySet()) {
                rotateEncryptedValues(entry.getValue(), path.isEmpty() ? entry.getKey() : f("%s.%s", path, entry.getKey()), outcome);
            }
        } else if (node instanceof List<?> list) {
            for (int i = 0; i < list.size(); i++) {
                rotateEncryptedValues(list.get(i), f("%s[%d]", path, i), outcome);
            }
        }
    }

    private static boolean isEncryptedValue(Document document) {
        return document.size() == 2
                && document.get(ENCRYPTED_VALUE_FIELD) instanceof String
                && document.get(SALT_FIELD) instanceof String;
    }

    private void rotateEncryptedValue(Document document, String path, OutcomeBuilder outcome) {
        final String value = document.getString(ENCRYPTED_VALUE_FIELD);
        final String salt = document.getString(SALT_FIELD);
        if (value.isEmpty() || salt.isEmpty()) {
            // An unset value, nothing is encrypted
            return;
        }
        final Optional<EncryptedValue> rotated = reEncrypt(value, salt, outcome);
        if (rotated.isEmpty()) {
            outcome.problem(path);
            return;
        }
        document.put(ENCRYPTED_VALUE_FIELD, rotated.get().value());
        document.put(SALT_FIELD, rotated.get().salt());
        outcome.rotated();
    }

    /**
     * @return the value encrypted with the new secret, or empty if it can't be decrypted with the old secret
     */
    private Optional<EncryptedValue> reEncrypt(String value, String salt, OutcomeBuilder outcome) {
        final String plainValue = oldValues.decrypt(EncryptedValue.builder()
                .value(value)
                .salt(salt)
                .isKeepValue(false)
                .isDeleteValue(false)
                .build());
        if (plainValue == null) {
            return Optional.empty();
        }
        final Optional<String> keystore = rotateKeystore(plainValue);
        keystore.ifPresent(k -> outcome.rotatedKeystore());
        return Optional.of(newValues.encrypt(keystore.orElse(plainValue)));
    }

    /**
     * Keystores stored as an encrypted value, like the CA keystore, are themselves protected by the password_secret.
     *
     * @return the keystore protected by the new secret, or empty if the value is not a keystore protected by the old secret
     */
    private Optional<String> rotateKeystore(String plainValue) {
        final byte[] keystoreBytes;
        try {
            keystoreBytes = Base64.getDecoder().decode(plainValue);
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
        try (ByteArrayInputStream in = new ByteArrayInputStream(keystoreBytes);
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            final KeyStore keystore = KeyStore.getInstance(PKCS12);
            keystore.load(in, oldSecret.toCharArray());
            KeystoreUtils.newStoreCopyContent(keystore, oldSecret.toCharArray(), newSecret.toCharArray())
                    .store(out, newSecret.toCharArray());
            return Optional.of(Base64.getEncoder().encodeToString(out.toByteArray()));
        } catch (GeneralSecurityException | IOException e) {
            return Optional.empty();
        }
    }

    private void rotateAccessToken(Document document, OutcomeBuilder outcome) {
        if (document.get(AccessTokenImpl.TOKEN_TYPE) instanceof Number type
                && type.intValue() == AccessTokenImpl.Type.AES_SIV.getIntValue()
                && document.get(AccessTokenImpl.TOKEN) instanceof String token) {
            final String plainToken = oldTokens.decrypt(token);
            if (plainToken == null) {
                outcome.problem(AccessTokenImpl.TOKEN);
                return;
            }
            document.put(AccessTokenImpl.TOKEN, newTokens.encrypt(plainToken));
            outcome.rotated();
        }
    }

    private void rotateContractKeystore(Document document, OutcomeBuilder outcome) {
        if (document.get(CONTRACT_KEYSTORE_VALUE_FIELD) instanceof String value && !value.isEmpty()
                && document.get(CONTRACT_KEYSTORE_SALT_FIELD) instanceof String salt) {
            final Optional<EncryptedValue> rotated = reEncrypt(value, salt, outcome);
            if (rotated.isEmpty()) {
                outcome.problem(CONTRACT_KEYSTORE_VALUE_FIELD);
                return;
            }
            document.put(CONTRACT_KEYSTORE_VALUE_FIELD, rotated.get().value());
            document.put(CONTRACT_KEYSTORE_SALT_FIELD, rotated.get().salt());
            outcome.rotated();
        }
    }

    private void rotateAwsSecretKey(Document payload, OutcomeBuilder outcome) {
        if (payload.get(AWS_SECRET_KEY_FIELD) instanceof String secretKey && !secretKey.isEmpty()
                && payload.get(AWS_SECRET_KEY_SALT_FIELD) instanceof String salt) {
            final String plainSecretKey = AESTools.decrypt(secretKey, oldSecret, salt);
            if (plainSecretKey == null) {
                outcome.problem(f("%s.%s", CLUSTER_CONFIG_PAYLOAD_FIELD, AWS_SECRET_KEY_FIELD));
                return;
            }
            final String newSalt = AESTools.generateNewSalt();
            payload.put(AWS_SECRET_KEY_FIELD, AESTools.encrypt(plainSecretKey, newSecret, newSalt));
            payload.put(AWS_SECRET_KEY_SALT_FIELD, newSalt);
            outcome.rotated();
        }
    }

    private static class OutcomeBuilder {
        private final String documentName;
        private final List<String> problems = new ArrayList<>();
        private int rotatedValues;
        private int rotatedKeystores;

        private OutcomeBuilder(String documentName) {
            this.documentName = documentName;
        }

        void rotated() {
            rotatedValues++;
        }

        void rotatedKeystore() {
            rotatedKeystores++;
        }

        void problem(String path) {
            problems.add(f("%s: %s", documentName, path));
        }

        Outcome build() {
            return new Outcome(rotatedValues, rotatedKeystores, List.copyOf(problems));
        }
    }
}
