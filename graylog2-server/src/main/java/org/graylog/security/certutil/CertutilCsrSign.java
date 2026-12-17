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
import org.bouncycastle.openssl.jcajce.JcaPEMWriter;
import org.graylog.security.certutil.console.CommandLineConsole;
import org.graylog.security.certutil.console.SystemConsole;
import org.graylog.security.certutil.csr.storage.CsrFileStorage;
import org.graylog.security.certutil.csr.storage.CsrStorage;
import org.graylog.security.pki.CertificateIssuer;
import org.graylog.security.pki.Csrs;
import org.graylog.security.pki.IssuanceRequest;
import org.graylog.security.pki.Issuer;
import org.graylog.security.pki.VerifiedCsr;
import org.graylog2.bootstrap.CliCommand;

import java.io.FileWriter;
import java.io.IOException;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.security.cert.X509Certificate;
import java.time.Clock;
import java.time.Duration;


@Command(name = "csrsign", description = "Signs a CSR using the given CA", groupNames = {"certutil"})
public class CertutilCsrSign implements CliCommand {
    @Option(name = "--ca", description = "Filename for the CA keystore")
    protected String caKeystoreFilename = "datanode-ca.p12";

    @Option(name = "--csrFile", description = "The CSR to sign")
    protected String csrFilename = "csr.csr";

    @Option(name = "--certFile", description = "Filename for the signed certificate")
    protected String certFilename = "datanode-cert.p12";

    private final CommandLineConsole console;

    private final CsrStorage csrStorage;

    public static final CommandLineConsole.Prompt PROMPT_ENTER_CA_PASSWORD = CommandLineConsole.prompt("Enter CA password: ");
    public static final CommandLineConsole.Prompt PROMPT_ENTER_CERTIFICATE_VALIDITY_IN_DAYS = CommandLineConsole.prompt("Enter certificate validity in days: ");

    public CertutilCsrSign() {
        this.console = new SystemConsole();
        this.csrStorage = new CsrFileStorage(csrFilename);
    }

    public CertutilCsrSign(String caKeystoreFilename, String csrFilename, String certFilename, CommandLineConsole console) {
        this.caKeystoreFilename = caKeystoreFilename;
        this.certFilename = certFilename;
        this.csrStorage = new CsrFileStorage(csrFilename);
        this.console = console;
    }

    @Override
    public void run() {
        console.printLine("This tool will generate a data-node certificate for HTTP communication (REST API)");

        // we'll use our own generated CA
            console.printLine("Generating a HTTP certificate signed by the datanode CA");

            final Path caKeystorePath = Path.of(caKeystoreFilename);
            console.printLine("Using certificate authority " + caKeystorePath.toAbsolutePath());

            try {
                char[] password = console.readPassword(PROMPT_ENTER_CA_PASSWORD);
                final Issuer ca = CertutilSupport.loadCa(caKeystorePath, password);
                final StringWriter csrPem = new StringWriter();
                try (JcaPEMWriter pemWriter = new JcaPEMWriter(csrPem)) {
                    pemWriter.writeObject(csrStorage.readCsr());
                }
                final VerifiedCsr csr = Csrs.parse(csrPem.toString());
                final int validityDays = console.readInt(PROMPT_ENTER_CERTIFICATE_VALIDITY_IN_DAYS);

                final X509Certificate cert = new CertificateIssuer(Clock.systemUTC()).issue(DataNodeProfiles.NODE, ca, csr,
                        IssuanceRequest.of(new NodeSans().forCsr(csr), Duration.ofDays(validityDays)));

                final Path certPath = Path.of(certFilename);
                writePem(certPath, cert);

                console.printLine("Certificate written to file " + certPath.toAbsolutePath());

                // TODO: provide good user-friendly error message for each exception type!
            } catch (Exception e) {
                throw new RuntimeException(e);
            }

    }

    private static void writePem(Path path, Object object) throws IOException {
        try (JcaPEMWriter pemWriter = new JcaPEMWriter(
                new FileWriter(path.toFile(), StandardCharsets.UTF_8))) {
            pemWriter.writeObject(object);
            pemWriter.flush();
        }
    }
}
