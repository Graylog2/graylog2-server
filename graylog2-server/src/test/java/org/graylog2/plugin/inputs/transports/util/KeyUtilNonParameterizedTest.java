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
package org.graylog2.plugin.inputs.transports.util;

import org.bouncycastle.operator.OperatorCreationException;
import org.bouncycastle.pkcs.PKCSException;
import org.graylog.testing.ResourceUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.GeneralSecurityException;
import java.security.PrivateKey;
import java.security.Security;

import static org.assertj.core.api.Assertions.assertThat;

public class KeyUtilNonParameterizedTest {
    @TempDir
    Path tempDir;

    @BeforeEach
    public void init() {
        Security.addProvider(new org.bouncycastle.jce.provider.BouncyCastleProvider());
    }

    @Test
    // Read a PKCS5 v2.0 encrypted private key in PKCS8 format
    public void testPrivateKeyFromProtectedFile() throws URISyntaxException, IOException, OperatorCreationException, PKCSException {
        final String password = "test";
        final PrivateKey privateKey = fileToKey(resourceToFile("server.key.pem.pkcs8.protected"), password);
        assertThat(privateKey).isNotNull();
    }

    @Test
    // Read a PKCS5 v1.5 encrypted private key in PKCS8 format
    public void testPrivateKeyFromLegacyProtectedFile() throws URISyntaxException, IOException, OperatorCreationException, PKCSException {
        final String password = "test";
        final PrivateKey privateKey = fileToKey(resourceToFile("server.key.pem.pkcs8.v1.protected"), password);
        assertThat(privateKey).isNotNull();
    }

    @Test
    public void testPrivateKeyFromUnprotectedFile() throws URISyntaxException, IOException, OperatorCreationException, PKCSException {
        final PrivateKey privateKey = fileToKey(resourceToFile("server.key.pem.pkcs8.unprotected"), null);
        assertThat(privateKey).isNotNull();
    }

    @Test
    public void testPrivateKeyFromPKCS1() throws URISyntaxException, IOException, OperatorCreationException, PKCSException {
        final PrivateKey privateKey = fileToKey(resourceToFile("server.key.unprotected.pkcs1"), null);
        assertThat(privateKey).isNotNull();
    }

    @Test
    // Read an encrypted private key in the traditional OpenSSL (PKCS1) format
    public void testPrivateKeyFromProtectedPKCS1() throws URISyntaxException, IOException, OperatorCreationException, PKCSException {
        final PrivateKey privateKey = fileToKey(resourceToFile("server.key.protected.pkcs1"), "test");
        final PrivateKey unprotectedKey = fileToKey(resourceToFile("server.key.unprotected.pkcs1"), null);
        assertThat(privateKey).isEqualTo(unprotectedKey);
    }

    @Test
    public void testGeneratePKSC8PrivateKey() throws GeneralSecurityException, IOException, OperatorCreationException, PKCSException, URISyntaxException {
        final PrivateKey privateKey = fileToKey(resourceToFile("server.key.pem.pkcs8.unprotected"), null);
        final String tmpPassword = "dummypassword";
        File pkcs8EncryptedKeyFile = KeyUtil.generatePKCS8FromPrivateKey(tempDir, tmpPassword.toCharArray(), privateKey);
        final PrivateKey retrievedKey = fileToKey(pkcs8EncryptedKeyFile, tmpPassword);
        assertThat(retrievedKey).hasToString(privateKey.toString());
    }

    private File resourceToFile(String fileName) throws URISyntaxException {
        return ResourceUtil.resourceToTmpFile("org/graylog2/plugin/inputs/transports/util/" + fileName, tempDir);
    }

    private PrivateKey fileToKey(File keyFile, String password) throws URISyntaxException, IOException, OperatorCreationException, PKCSException {
        return KeyUtil.privateKeyFromFile(password, keyFile);
    }
}
