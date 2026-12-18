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
import org.apache.commons.lang3.RandomStringUtils;
import org.graylog.security.certutil.console.CommandLineConsole;
import org.graylog.security.certutil.console.SystemConsole;
import org.graylog.security.pki.CertificateIssuer;
import org.graylog.security.pki.GeneratedCertificate;
import org.graylog.security.pki.IssuanceRequest;
import org.graylog.security.pki.Issuer;
import org.graylog.security.pki.SubjectName;
import org.graylog2.bootstrap.CliCommand;
import org.graylog2.plugin.Tools;

import java.io.FileOutputStream;
import java.io.IOException;
import java.net.InetAddress;
import java.nio.file.Path;
import java.security.KeyStore;
import java.security.KeyStoreException;
import java.security.NoSuchAlgorithmException;
import java.security.UnrecoverableKeyException;
import java.security.cert.CertificateException;
import java.security.cert.X509Certificate;
import java.time.Clock;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.graylog.security.certutil.CertConstants.PKCS12;


@Command(name = "cert", description = "Manage certificates for data-node", groupNames = {"certutil"})
public class CertutilCert implements CliCommand {

    @Option(name = "--ca", description = "Filename for the CA keystore")
    protected String caKeystoreFilename = "datanode-ca.p12";

    @Option(name = "--keystore", description = "Filename for the generated keystore")
    protected String nodeKeystoreFilename = "datanode-transport-certificates.p12";

    private final CommandLineConsole console;

    public static final CommandLineConsole.Prompt PROMPT_ENTER_CA_PASSWORD = CommandLineConsole.prompt("Enter CA password: ");
    public static final CommandLineConsole.Prompt PROMPT_ENTER_CERT_ALTERNATIVE_NAMES = CommandLineConsole.prompt("Enter alternative names (addresses) of this node [comma separated]: ");
    public static final CommandLineConsole.Prompt PROMPT_ENTER_CERTIFICATE_PASSWORD = CommandLineConsole.prompt("Enter datanode certificate password: ");

    public CertutilCert() {
        this.console = new SystemConsole();
    }

    public CertutilCert(String caKeystoreFilename, String nodeKeystoreFilename, CommandLineConsole console) {
        this.caKeystoreFilename = caKeystoreFilename;
        this.nodeKeystoreFilename = nodeKeystoreFilename;
        this.console = console;
    }

    @Override
    public void run() {
        console.printLine("This tool will generate a data-node certificate signed by provided certificate authority");

        final Path caKeystorePath = Path.of(caKeystoreFilename);

        console.printLine("Using certificate authority " + caKeystorePath.toAbsolutePath());

        try {
            char[] password = console.readPassword(PROMPT_ENTER_CA_PASSWORD);
            final Issuer ca = CertutilSupport.loadCa(caKeystorePath, password);

            console.printLine("Successfully read CA from the keystore");

            console.printLine("Generating private key and certificate for this datanode");

            final List<String> names = new ArrayList<>(List.of(
                    "localhost",
                    Tools.getLocalHostname(),
                    String.valueOf(InetAddress.getLocalHost()),
                    "127.0.0.1",
                    "ip6-localhost"));
            names.addAll(Arrays.asList(console.readLine(PROMPT_ENTER_CERT_ALTERNATIVE_NAMES).split(",")));

            final GeneratedCertificate node = new CertificateIssuer(Clock.systemUTC()).issue(
                    CertutilSupport.NODE_KEYSTORE, ca,
                    IssuanceRequest.of(SubjectName.cn(Tools.getLocalCanonicalHostname()), CertutilSupport.toSans(names),
                            CertutilSupport.MAX_NODE_LIFETIME));

            KeyStore nodeKeystore = KeyStore.getInstance(PKCS12);
            nodeKeystore.load(null, null);

            char[] nodeKeystorePassword = console.readPassword(PROMPT_ENTER_CERTIFICATE_PASSWORD);

            // This will be the only key in the keystore, we don't care much about the alias. To make sure we are
            // not dependent on a specific alias, we can generate a random alphabetic sequence.
            nodeKeystore.setKeyEntry(RandomStringUtils.secure().nextAlphabetic(10), node.privateKey(), nodeKeystorePassword,
                    new X509Certificate[]{node.certificate(), ca.certificate()});


            final Path nodeKeystorePath = Path.of(nodeKeystoreFilename);
            try (FileOutputStream store = new FileOutputStream(nodeKeystorePath.toFile())) {
                nodeKeystore.store(store, nodeKeystorePassword);
                console.printLine("Private key and certificate for this datanode successfully saved into " + nodeKeystorePath.toAbsolutePath());
            }

            // TODO: provide good user-friendly error message for each exception type!
        } catch (KeyStoreException | IOException | CertificateException | NoSuchAlgorithmException |
                 UnrecoverableKeyException e) {
            throw new RuntimeException(e);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }

    }

}
