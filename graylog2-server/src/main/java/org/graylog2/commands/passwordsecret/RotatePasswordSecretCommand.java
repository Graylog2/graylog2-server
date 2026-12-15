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

import com.github.joschi.jadconfig.Parameter;
import com.github.joschi.jadconfig.documentation.Documentation;
import com.github.rvesse.airline.annotations.Command;
import com.github.rvesse.airline.annotations.Option;
import com.google.inject.Module;
import jakarta.annotation.Nonnull;
import org.graylog2.Configuration;
import org.graylog2.bindings.ConfigurationModule;
import org.graylog2.cluster.ClusterConfigServiceImpl;
import org.graylog2.commands.AbstractNodeCommand;
import org.graylog2.featureflag.FeatureFlags;
import org.graylog2.plugin.cluster.ClusterConfigService;

import java.io.BufferedReader;
import java.io.Console;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.util.List;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.graylog2.shared.utilities.StringUtils.f;

/**
 * Changes the password_secret by re-encrypting everything in MongoDB that is encrypted with the previous secret. The new
 * secret is the configured password_secret. The previous one is read from the previous_password_secret setting or, if
 * that is not set, from the console or the first line of the standard input.
 */
@Command(name = "rotate-password-secret", description = "Re-encrypts all values in MongoDB, encrypted with the previous "
        + "password_secret, with the configured password_secret. All Graylog servers and Data Nodes must be stopped.")
public class RotatePasswordSecretCommand extends AbstractNodeCommand {

    @Option(name = "--dry-run", description = "Only report the values that would be re-encrypted, change nothing.")
    private boolean dryRun = false;

    @Option(name = "--force", description = "Rotate even if users with legacy SHA-1 password hashes exist, "
            + "which can't log in afterwards, or the stored password_secret check value is missing.")
    private boolean force = false;

    public RotatePasswordSecretCommand() {
        super("rotate-password-secret", new RotationConfiguration());
    }

    @Override
    protected @Nonnull List<Module> getNodeCommandBindings(FeatureFlags featureFlags) {
        return List.of(binder -> {
            binder.install(new ConfigurationModule((Configuration) configuration));
            binder.bind(ClusterConfigService.class).to(ClusterConfigServiceImpl.class).asEagerSingleton();
        });
    }

    @Override
    protected @Nonnull List<Object> getNodeCommandConfigurationBeans() {
        return List.of();
    }

    @Override
    protected void startCommand() {
        final String configuredPreviousSecret = ((RotationConfiguration) configuration).previousPasswordSecret;
        final String previousSecret = configuredPreviousSecret != null ? configuredPreviousSecret : readPreviousSecret();
        try {
            injector.getInstance(PasswordSecretRotation.class).run(previousSecret, dryRun, force, System.out);
        } catch (PasswordSecretRotation.RotationException e) {
            System.err.println(f("ERROR: %s", e.getMessage()));
            System.exit(1);
        }
        if (configuredPreviousSecret != null && !dryRun) {
            System.out.println("Remove previous_password_secret from the configuration, it is not needed anymore.");
        }
        System.exit(0);
    }

    private static String readPreviousSecret() {
        final Console console = System.console();
        if (console != null) {
            final char[] secret = console.readPassword("Previous password_secret: ");
            if (secret == null) {
                System.err.println("ERROR: No previous password_secret entered.");
                System.exit(1);
            }
            return new String(secret);
        }
        try {
            final String secret = new BufferedReader(new InputStreamReader(System.in, UTF_8)).readLine();
            if (secret == null) {
                System.err.println("ERROR: Set previous_password_secret in the configuration or pass it as the first line of the standard input.");
                System.exit(1);
            }
            return secret;
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to read the previous password_secret", e);
        }
    }

    private static class RotationConfiguration extends Configuration {
        @Documentation(value = "The previous password_secret, only read by the rotate-password-secret command. "
                + "Remove it after the rotation.", visible = false)
        @Parameter("previous_password_secret")
        private String previousPasswordSecret;

        @Override
        public boolean withPlugins() {
            return false;
        }

        @Override
        public boolean withInputs() {
            return false;
        }
    }
}
