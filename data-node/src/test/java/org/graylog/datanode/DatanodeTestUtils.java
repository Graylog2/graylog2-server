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
package org.graylog.datanode;

import com.github.joschi.jadconfig.JadConfig;
import com.github.joschi.jadconfig.RepositoryException;
import com.github.joschi.jadconfig.ValidationException;
import com.github.joschi.jadconfig.repositories.InMemoryRepository;
import com.google.common.eventbus.EventBus;
import jakarta.annotation.Nonnull;
import org.apache.commons.lang3.RandomStringUtils;
import org.bouncycastle.pkcs.PKCS10CertificationRequest;
import org.graylog.datanode.configuration.DatanodeConfiguration;
import org.graylog.datanode.configuration.DatanodeDirectories;
import org.graylog.datanode.configuration.DatanodeKeystore;
import org.graylog.security.certutil.CertRequest;
import org.graylog.security.certutil.CertificateGenerator;
import org.graylog.security.certutil.KeyPair;
import org.graylog.security.certutil.cert.CertificateChain;
import org.graylog.security.certutil.csr.CsrSigner;
import org.graylog2.security.jwt.IndexerJwtAuthToken;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.cert.X509Certificate;
import java.time.Duration;
import java.util.List;
import java.util.Map;

public class DatanodeTestUtils {

    private static final CertificateGenerator CERTIFICATE_GENERATOR = new CertificateGenerator(1024);

    public static Configuration datanodeConfiguration(Map<String, String> properties, Path tempDir) throws RepositoryException, ValidationException {
        final Configuration configuration = new Configuration();
        final InMemoryRepository mandatoryProps = new InMemoryRepository(Map.of(
                "password_secret", "thisisverysecretpassword",
                "opensearch_logs_location", createDir(tempDir, "opensearch_logs"),
                "opensearch_config_location", createDir(tempDir, "opensearch_config"),
                "opensearch_data_location", createDir(tempDir, "opensearch_data"),
                "node_id_file", tempDir.resolve("node_id").toAbsolutePath().toString()
        ));
        new JadConfig(List.of(mandatoryProps, new InMemoryRepository(properties)), configuration).process();
        return configuration;
    }

    @Nonnull
    private static String createDir(Path tempDir, String dir) {
        try {
            return Files.createDirectory(tempDir.resolve(dir)).toAbsolutePath().toString();
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    public static DatanodeDirectories tempDirectories(Path tempDir) {
        return new DatanodeDirectories(tempDir, tempDir, tempDir, tempDir);
    }

    public static KeyPair generateKeyPair(Duration validity) throws Exception {
        final CertRequest certRequest = CertRequest.selfSigned(RandomStringUtils.secure().nextAlphanumeric(10))
                .isCA(false)
                .validity(validity);
        return CERTIFICATE_GENERATOR.generateKeyPair(certRequest);
    }

    public static KeyPair generateCAKeyPair(Duration validity) throws Exception {
        final CertRequest certRequest = CertRequest.selfSigned(RandomStringUtils.secure().nextAlphanumeric(10))
                .isCA(true)
                .validity(validity);
        return CERTIFICATE_GENERATOR.generateKeyPair(certRequest);
    }

    /**
     * Datanode keystore with a certificate signed by a CA, as after provisioning or renewal.
     */
    public static DatanodeKeystore signedDatanodeKeystore(Path tempDir, Duration certValidity, List<String> altNames) throws Exception {
        final DatanodeKeystore datanodeKeystore = new DatanodeKeystore(tempDirectories(tempDir), "foobar", new EventBus());
        datanodeKeystore.create(generateKeyPair(certValidity));
        signCertificate(datanodeKeystore, certValidity, altNames);
        return datanodeKeystore;
    }

    /**
     * Replaces the certificate of the keystore with one signed by a new CA.
     */
    public static void signCertificate(DatanodeKeystore datanodeKeystore, Duration certValidity, List<String> altNames) throws Exception {
        final PKCS10CertificationRequest csr = datanodeKeystore.createCertificateSigningRequest("my-hostname", altNames);
        final KeyPair ca = CERTIFICATE_GENERATOR.generateKeyPair(CertRequest.selfSigned("Graylog CA").isCA(true).validity(Duration.ofDays(365)));
        final X509Certificate datanodeCert = new CsrSigner().sign(ca.privateKey(), ca.certificate(), csr, (int) certValidity.toDays());
        datanodeKeystore.replaceCertificatesInKeystore(new CertificateChain(datanodeCert, List.of(ca.certificate())));
    }

    public static DatanodeConfiguration mockDatanodeConfiguration(Path tempDir) {
        return new DatanodeConfiguration(
                new OpensearchDistribution(tempDir, "2.19.6"),
                DatanodeTestUtils.tempDirectories(tempDir),
                100,
                IndexerJwtAuthToken.disabled()
        );
    }
}
