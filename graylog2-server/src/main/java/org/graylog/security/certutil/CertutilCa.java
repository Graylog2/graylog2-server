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
package org.graylog.security.certutil;

import com.github.rvesse.airline.annotations.Command;
import com.github.rvesse.airline.annotations.Option;
import org.graylog.security.certutil.console.CommandLineConsole;
import org.graylog.security.certutil.console.SystemConsole;
import org.graylog.security.certutil.keystore.storage.KeystoreFileStorage;
import org.graylog.security.pki.CertificateIssuer;
import org.graylog.security.pki.GeneratedCertificate;
import org.graylog.security.pki.SubjectName;
import org.graylog2.bootstrap.CliCommand;

import java.nio.file.Path;
import java.security.KeyStore;
import java.security.cert.X509Certificate;
import java.time.Clock;

import static org.graylog.security.certutil.CertConstants.CA_KEY_ALIAS;
import static org.graylog.security.certutil.CertConstants.PKCS12;

@Command(name = "ca", description = "Manage certificate authority for data-node", groupNames = {"certutil"})
public class CertutilCa implements CliCommand {

    public static final String DEFAULT_ORGANIZATION_NAME = "Graylog CA";
    @Option(name = "--filename", description = "Filename for the CA keystore")
    protected String keystoreFilename = "datanode-ca.p12";
    private final CommandLineConsole console;
    private final KeystoreFileStorage caKeystoreStorage;
    public static final CommandLineConsole.Prompt PROMPT_ENTER_CA_PASSWORD = CommandLineConsole.prompt("Enter CA password: ");

    public CertutilCa() {
        this.console = new SystemConsole();
        this.caKeystoreStorage = new KeystoreFileStorage();
    }

    public CertutilCa(String keystoreFilename, CommandLineConsole console) {
        this.keystoreFilename = keystoreFilename;
        this.console = console;
        this.caKeystoreStorage = new KeystoreFileStorage();
    }

    @Override
    public void run() {
        try {
            console.printLine("This tool will generate a self-signed certificate authority for datanode");
            char[] password = this.console.readPassword(PROMPT_ENTER_CA_PASSWORD);
            console.printLine("Generating datanode CA");

            final GeneratedCertificate ca = new CertificateIssuer(Clock.systemUTC()).createRootCa(
                    DataNodeProfiles.ca(CertutilSupport.CA_VALIDITY), SubjectName.cn(DEFAULT_ORGANIZATION_NAME));
            final KeyStore caKeystore = KeyStore.getInstance(PKCS12);
            caKeystore.load(null, null);
            caKeystore.setKeyEntry(CA_KEY_ALIAS, ca.privateKey(), password, new X509Certificate[]{ca.certificate()});

            console.printLine("Private key and certificate for the CA generated");

            final Path keystorePath = Path.of(keystoreFilename);
            caKeystoreStorage.writeKeyStore(keystorePath, caKeystore, password, null);
            console.printLine("Keys and certificates stored in " + keystorePath.toAbsolutePath());
        } catch (Exception e) {
            throw new RuntimeException("Failed to generate CA certificate", e);
        }
    }
}
