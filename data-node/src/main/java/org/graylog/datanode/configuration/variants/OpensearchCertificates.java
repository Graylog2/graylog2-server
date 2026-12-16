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
package org.graylog.datanode.configuration.variants;

import jakarta.annotation.Nullable;
import org.graylog.security.certutil.keystore.storage.KeystoreUtils;

import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManager;
import javax.net.ssl.X509TrustManager;
import java.io.IOException;
import java.security.GeneralSecurityException;
import java.security.KeyStore;
import java.security.KeyStoreException;
import java.security.SecureRandom;
import java.security.cert.X509Certificate;
import java.util.function.Supplier;

public class OpensearchCertificates {

    private final Supplier<KeyStore> httpKeystore;
    private final Supplier<KeyStore> transportKeystore;

    @Nullable
    private final String transportKeyAlias;
    @Nullable
    private final String httpKeyAlias;


    private final char[] password;

    public OpensearchCertificates(char[] password, Supplier<KeyStore> httpKeystore, @Nullable String httpKeyAlias, Supplier<KeyStore> transportKeystore, @Nullable String transportKeyAlias) {
        this.httpKeystore = httpKeystore;
        this.transportKeystore = transportKeystore;
        this.transportKeyAlias = transportKeyAlias;
        this.httpKeyAlias = httpKeyAlias;
        this.password = password;
    }

    public static OpensearchCertificates none() {
        return new OpensearchCertificates(null, null, null, null, null);
    }

    public Supplier<KeyStore> getHttpKeystore() {
        return httpKeystore;
    }

    public Supplier<KeyStore> getTransportKeystore() {
        return transportKeystore;
    }

    @Nullable
    public String getTransportKeyAlias() {
        return transportKeyAlias;
    }

    @Nullable
    public String getHttpKeyAlias() {
        return httpKeyAlias;
    }

    public char[] getPassword() {
        return password;
    }

    public boolean hasCertificates() {
        return getHttpKeystore() != null && getTransportKeystore() != null;
    }

    /**
     * Subject DN of the transport certificate, in RFC 2253 format.
     */
    public String getTransportCertificateSubjectDn() throws GeneralSecurityException {
        final KeyStore keystore = transportKeystore.get();
        final X509Certificate certificate = (X509Certificate) keystore.getCertificate(transportKeyAlias(keystore));
        return certificate.getSubjectX500Principal().getName();
    }

    /**
     * SSL context presenting the transport certificate as a TLS client certificate. Transport certificates are
     * required to support client authentication, as opensearch nodes use them to connect to each other. HTTP
     * certificates often allow only server authentication, so they can't be used for this purpose.
     */
    public SSLContext createTransportClientSslContext(X509TrustManager trustManager) throws GeneralSecurityException {
        final KeyStore keystore = transportKeystore.get();
        final String alias = transportKeyAlias(keystore);

        // the keystore may hold more keys, limit the key manager to the one opensearch uses for transport
        final KeyStore clientKeystore = KeyStore.getInstance("PKCS12");
        try {
            clientKeystore.load(null, null);
        } catch (IOException e) {
            throw new GeneralSecurityException("Failed to initialize client keystore", e);
        }
        clientKeystore.setKeyEntry(alias, keystore.getKey(alias, password), password, keystore.getCertificateChain(alias));

        final KeyManagerFactory kmf = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
        kmf.init(clientKeystore, password);
        final SSLContext sslContext = SSLContext.getInstance("TLS");
        sslContext.init(kmf.getKeyManagers(), new TrustManager[]{trustManager}, new SecureRandom());
        return sslContext;
    }

    private String transportKeyAlias(KeyStore keystore) throws KeyStoreException {
        return KeystoreUtils.findPrivateKeyAlias(keystore, transportKeyAlias)
                .orElseThrow(() -> new KeyStoreException("Transport keystore doesn't contain any private key entry"));
    }
}
