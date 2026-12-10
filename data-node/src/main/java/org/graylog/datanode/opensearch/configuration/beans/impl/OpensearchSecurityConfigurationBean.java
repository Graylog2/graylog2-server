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
package org.graylog.datanode.opensearch.configuration.beans.impl;

import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableMap;
import jakarta.annotation.Nonnull;
import jakarta.inject.Inject;
import org.apache.commons.lang3.RandomStringUtils;
import org.graylog.datanode.Configuration;
import org.graylog.datanode.configuration.OpensearchConfigurationException;
import org.graylog.datanode.configuration.variants.OpensearchCertificates;
import org.graylog.datanode.configuration.variants.OpensearchCertificatesProvider;
import org.graylog.datanode.opensearch.configuration.OpensearchConfigurationParams;
import org.graylog.datanode.process.configuration.beans.DatanodeConfigurationBean;
import org.graylog.datanode.process.configuration.beans.DatanodeConfigurationPart;
import org.graylog.datanode.process.configuration.beans.OpensearchKeystoreItem;
import org.graylog.datanode.process.configuration.beans.OpensearchKeystoreStringItem;
import org.graylog.datanode.process.configuration.files.KeystoreConfigFile;
import org.graylog.datanode.process.configuration.files.OpensearchSecurityConfigurationFile;
import org.graylog.security.certutil.CaTruststore;
import org.graylog.security.certutil.csr.InMemoryKeystoreInformation;
import org.graylog.security.certutil.csr.KeystoreInformation;
import org.graylog2.indexer.security.IndexerAdminCertConstants;
import org.graylog2.security.JwtSecret;
import org.graylog2.security.TruststoreCreator;
import org.graylog2.security.TruststoreUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.KeyStore;
import java.security.KeyStoreException;
import java.security.cert.Certificate;
import java.security.cert.X509Certificate;
import java.util.Collection;
import java.util.Enumeration;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

public class OpensearchSecurityConfigurationBean implements DatanodeConfigurationBean<OpensearchConfigurationParams> {

    private static final Logger LOG = LoggerFactory.getLogger(OpensearchSecurityConfigurationBean.class);

    private static final String KEYSTORE_FORMAT = "PKCS12";
    private static final String TRUSTSTORE_FORMAT = "PKCS12";

    /**
     * This filename is used only internally - we copy user-provided certificates to this location and
     * we configure opensearch to read this file. It doesn't have to match naming provided by user.
     * The target configuration is regenerated during each startup, so it could also be a random filename
     * as long as we use the same name as a copy-target and opensearch config property.
     */
    public static final String TARGET_DATANODE_HTTP_KEYSTORE_FILENAME = "http-keystore.p12";
    /**
     * This filename is used only internally - we copy user-provided certificates to this location and
     * we configure opensearch to read this file. It doesn't have to match naming provided by user.
     * The target configuration is regenerated during each startup, so it could also be a random filename
     * as long as we use the same name as a copy-target and opensearch config property.
     */
    public static final String TARGET_DATANODE_TRANSPORT_KEYSTORE_FILENAME = "transport-keystore.p12";

    /**
     * Truststore for outgoing connections of the opensearch JVM (e.g. snapshot repositories like S3, Azure, GCS).
     * Contains the JVM default CAs, because setting javax.net.ssl.trustStore replaces them entirely.
     */
    private static final Path TRUSTSTORE_FILE = Path.of("datanode-truststore.p12");

    /**
     * Truststore of the opensearch security plugin, used to verify certificates of connections on the transport
     * and HTTP layers. It contains only what's needed to verify datanode and Graylog certificates: the chains
     * of the configured node certificates, their root CAs and the Graylog CA.
     */
    private static final Path TLS_TRUSTSTORE_FILE = Path.of("datanode-tls-truststore.p12");

    private final Set<OpensearchCertificatesProvider> opensearchCertificatesProviders;
    private final Configuration localConfiguration;
    private final JwtSecret jwtSecret;
    private final CaTruststore caTruststore;

    @Inject
    public OpensearchSecurityConfigurationBean(Set<OpensearchCertificatesProvider> opensearchCertificatesProviders,
                                               final Configuration localConfiguration,
                                               final JwtSecret jwtSecret,
                                               final CaTruststore caTruststore) {
        this.opensearchCertificatesProviders = opensearchCertificatesProviders;
        this.localConfiguration = localConfiguration;
        this.jwtSecret = jwtSecret;
        this.caTruststore = caTruststore;
    }

    @Override
    public DatanodeConfigurationPart buildConfigurationPart(OpensearchConfigurationParams opensearchConfigurationParams) {

        final DatanodeConfigurationPart.Builder configurationBuilder = DatanodeConfigurationPart.builder();

        Optional<OpensearchCertificates> opensearchCertificates = opensearchCertificatesProviders.stream()
                .filter(s -> s.isConfigured(localConfiguration))
                .findFirst()
                .map(OpensearchCertificatesProvider::build);

        configurationBuilder.securityConfigured(opensearchCertificates.isPresent()); // Caution, this may include insecure_startup config with no certs!
        opensearchCertificates.ifPresent(configurationBuilder::opensearchCertificates);

        final String truststorePassword = RandomStringUtils.secure().nextAlphabetic(256);

        final TruststoreCreator tlsTruststoreCreator = TruststoreCreator.newEmpty();

        opensearchCertificates.filter(OpensearchCertificates::hasCertificates).ifPresent(c -> {
            try {
                // only the chain of the key opensearch actually uses (configured alias or the first private key)
                tlsTruststoreCreator.addCertificates(c.getHttpKeystore().get(), c.getHttpKeyAlias());
                tlsTruststoreCreator.addCertificates(c.getTransportKeystore().get(), c.getTransportKeyAlias());
                // Chains often don't include their root CA. Other nodes may use other intermediate CAs of the same
                // root, so the root has to be trusted too. It's taken from the JVM truststore, nothing else from there.
                final Optional<KeyStore> jvmTruststore = TruststoreUtils.loadJvmTruststore();
                if (jvmTruststore.isPresent()) {
                    tlsTruststoreCreator.addIssuersFrom(jvmTruststore.get());
                }
                // Graylog server authenticates some requests (e.g. outdated indices check) with a short-lived client
                // certificate signed by the Graylog CA. User-provided certificates don't have the Graylog CA
                // in their chain, without it opensearch would reject the client certificate with 401.
                final Optional<KeyStore> graylogCa = graylogCaTruststore();
                if (graylogCa.isPresent()) {
                    tlsTruststoreCreator.addCertificates(graylogCa.get());
                }
            } catch (KeyStoreException e) {
                throw new RuntimeException(e);
            }
        });

        // Outgoing connections trust everything the security plugin trusts plus the JVM default CAs. The certificates
        // of the nodes are needed too, e.g. for S3 compatible storage with certificates issued by the same private CA.
        final TruststoreCreator truststoreCreator = outgoingTruststore(tlsTruststoreCreator.getTruststore());

        return configurationBuilder
                .properties(properties(opensearchCertificates))
                .keystoreItems(keystoreItems(truststorePassword, opensearchCertificates))
                .javaOpts(javaOptions(truststorePassword))
                .trustStore(truststoreCreator.getTruststore())
                .withConfigFile(truststoreFile(TRUSTSTORE_FILE, truststoreCreator, truststorePassword))
                .withConfigFile(truststoreFile(TLS_TRUSTSTORE_FILE, tlsTruststoreCreator, truststorePassword))
                .withConfigFile(new OpensearchSecurityConfigurationFile(jwtSecret, localConfiguration.getIndexerJwtAuthTokenClockSkewTolerance()))
                .build();
    }

    /**
     * The Graylog CA is optional, there is no CA if all certificates are provided by the user. In such case
     * the result is empty. A CA that exists but can't be loaded (file not readable, wrong password_secret, corrupted data)
     * should not prevent opensearch from starting, so we only log a warning.
     */
    private Optional<KeyStore> graylogCaTruststore() {
        try {
            return caTruststore.getTrustStore();
        } catch (RuntimeException e) {
            LOG.warn("Failed to load Graylog CA, it won't be added to the opensearch truststore", e);
            return Optional.empty();
        }
    }

    private static TruststoreCreator outgoingTruststore(KeyStore tlsTruststore) {
        try {
            return TruststoreCreator.newDefaultJvm().addCertificates(tlsTruststore);
        } catch (KeyStoreException e) {
            throw new RuntimeException(e);
        }
    }

    @Nonnull
    private KeystoreConfigFile truststoreFile(Path path, TruststoreCreator truststoreCreator, String truststorePassword) {
        final InMemoryKeystoreInformation keystore = new InMemoryKeystoreInformation(truststoreCreator.getTruststore(), truststorePassword.toCharArray());
        return new KeystoreConfigFile(path, keystore);
    }


    private Map<String, Object> properties(Optional<OpensearchCertificates> opensearchCertificates) {
        final ImmutableMap.Builder<String, Object> config = ImmutableMap.builder();

        if (localConfiguration.getOpensearchAuditLog() != null && !localConfiguration.getOpensearchAuditLog().isBlank()) {
            config.put("plugins.security.audit.type", localConfiguration.getOpensearchAuditLog());
        }

        // enable admin access via the REST API
        config.put("plugins.security.restapi.admin.enabled", "true");


        if (opensearchCertificates.map(OpensearchCertificates::hasCertificates).orElse(false)) {
            config.putAll(commonSecurityConfig());

            // DNs contain commas, they have to be written as a list. Opensearch would split a plain string by comma.
            opensearchCertificates.map(this::adminDns)
                    .ifPresent(adminDns -> config.put("plugins.security.authcz.admin_dn", adminDns));

            config.put("plugins.security.ssl.transport.keystore_type", KEYSTORE_FORMAT);
            config.put("plugins.security.ssl.transport.keystore_filepath", TARGET_DATANODE_TRANSPORT_KEYSTORE_FILENAME);

            opensearchCertificates.map(OpensearchCertificates::getTransportKeyAlias)
                    .ifPresent(alias -> config.put("plugins.security.ssl.transport.keystore_alias", alias));

            config.put("plugins.security.ssl.transport.truststore_type", TRUSTSTORE_FORMAT);
            config.put("plugins.security.ssl.transport.truststore_filepath", TLS_TRUSTSTORE_FILE.toString());

            config.put("plugins.security.ssl.http.enabled", "true");

            config.put("plugins.security.ssl.http.keystore_type", KEYSTORE_FORMAT);
            config.put("plugins.security.ssl.http.keystore_filepath", TARGET_DATANODE_HTTP_KEYSTORE_FILENAME);

            opensearchCertificates.map(OpensearchCertificates::getHttpKeyAlias)
                    .ifPresent(alias -> config.put("plugins.security.ssl.http.keystore_alias", alias));

            config.put("plugins.security.ssl.http.truststore_type", TRUSTSTORE_FORMAT);
            config.put("plugins.security.ssl.http.truststore_filepath", TLS_TRUSTSTORE_FILE.toString());

            // enable client cert auth
            config.put("plugins.security.ssl.http.clientauth_mode", "OPTIONAL");
        } else {
            config.put("plugins.security.disabled", "true");
            config.put("plugins.security.ssl.http.enabled", "false");
        }
        return config.build();
    }

    /**
     * Besides the short-lived admin certificates minted by Graylog, the datanode's own transport certificate
     * is an admin as well. The datanode needs admin access to keep the security index in sync with the
     * configuration files, and it can't rely on the Graylog CA, which doesn't exist with user-provided certificates.
     * Admin DNs are evaluated by the node receiving the REST request, so each node registers only its own DN.
     */
    private List<String> adminDns(OpensearchCertificates certificates) {
        try {
            final String transportDn = certificates.getTransportCertificateSubjectDn();
            return List.of(IndexerAdminCertConstants.ADMIN_DN, transportDn);
        } catch (GeneralSecurityException e) {
            throw new OpensearchConfigurationException("Failed to read subject of the transport certificate", e);
        }
    }

    private List<String> javaOptions(String truststorePassword) {
        final ImmutableList.Builder<String> builder = ImmutableList.builder();
        builder.add("-Djavax.net.ssl.trustStore=" + TRUSTSTORE_FILE);
        builder.add("-Djavax.net.ssl.trustStorePassword=" + truststorePassword);
        builder.add("-Djavax.net.ssl.trustStoreType=pkcs12");
        return builder.build();
    }

    private Map<String, String> commonSecurityConfig() {
        final ImmutableMap.Builder<String, String> config = ImmutableMap.builder();
        config.put("plugins.security.disabled", "false");

        config.put("plugins.security.ssl.certificates_hot_reload.enabled", "true");

        config.put("plugins.security.nodes_dn", "CN=*");
        config.put("plugins.security.allow_default_init_securityindex", "true");

        config.put("plugins.security.enable_snapshot_restore_privilege", "true");
        config.put("plugins.security.check_snapshot_restore_write_privileges", "true");
        config.put("plugins.security.restapi.roles_enabled", "all_access,security_rest_api_access");
        config.put("plugins.security.system_indices.enabled", "false");
//        config.put("plugins.security.system_indices.indices", ".plugins-ml-model,.plugins-ml-task,.opendistro-alerting-config,.opendistro-alerting-alert*,.opendistro-anomaly-results*,.opendistro-anomaly-detector*,.opendistro-anomaly-checkpoints,.opendistro-anomaly-detection-state,.opendistro-reports-*,.opensearch-notifications-*,.opensearch-notebooks,.opensearch-observability,.opendistro-asynchronous-search-response*,.replication-metadata-store,.opendistro-ism-config,.opendistro-job-scheduler-lock");

        return config.build();
    }

    private Collection<OpensearchKeystoreItem> keystoreItems(String truststorePassword, Optional<OpensearchCertificates> reloadableCertificates) {
        final ImmutableList.Builder<OpensearchKeystoreItem> config = ImmutableList.builder();
        config.add(new OpensearchKeystoreStringItem("plugins.security.ssl.transport.truststore_password_secure", truststorePassword));
        config.add(new OpensearchKeystoreStringItem("plugins.security.ssl.http.truststore_password_secure", truststorePassword));
        reloadableCertificates.map(OpensearchCertificates::getPassword).map(String::new).ifPresent(p -> {
            config.add(new OpensearchKeystoreStringItem("plugins.security.ssl.http.keystore_password_secure", p));
            config.add(new OpensearchKeystoreStringItem("plugins.security.ssl.transport.keystore_password_secure", p));
        });
        return config.build();
    }


    private void logCertificateInformation(String certificateType, KeystoreInformation keystore) {
        try {
            final KeyStore instance = keystore.loadKeystore();
            final Enumeration<String> aliases = instance.aliases();
            while (aliases.hasMoreElements()) {
                final Certificate cert = instance.getCertificate(aliases.nextElement());
                if (cert instanceof X509Certificate x509Certificate) {
                    final String alternativeNames = x509Certificate.getSubjectAlternativeNames()
                            .stream()
                            .map(san -> san.get(1))
                            .map(Object::toString)
                            .collect(Collectors.joining(", "));
                    LOG.info("Opensearch {} has following alternative names: {}", certificateType, alternativeNames);
                    LOG.info("Opensearch {} has following serial number: {}", certificateType, ((X509Certificate) cert).getSerialNumber());
                    LOG.info("Opensearch {} has following validity: {} - {}", certificateType, ((X509Certificate) cert).getNotBefore(), ((X509Certificate) cert).getNotAfter());
                }
            }
        } catch (Exception e) {
            throw new OpensearchConfigurationException("Failed to load kestore", e);
        }
    }
}
