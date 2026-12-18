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
import com.google.common.annotations.VisibleForTesting;
import com.google.inject.Module;
import jakarta.annotation.Nonnull;
import jakarta.annotation.Nullable;
import org.graylog.security.certutil.console.CommandLineConsole;
import org.graylog.security.certutil.console.SystemConsole;
import org.graylog2.Configuration;
import org.graylog2.bindings.ConfigurationModule;
import org.graylog2.cluster.ClusterConfigServiceImpl;
import org.graylog2.commands.AbstractNodeCommand;
import org.graylog2.featureflag.FeatureFlags;
import org.graylog2.plugin.cluster.ClusterConfigService;

import java.util.List;

import static org.graylog.security.certutil.console.CommandLineConsole.prompt;
import static org.graylog2.shared.utilities.StringUtils.f;

/**
 * Changes the password_secret by re-encrypting everything in MongoDB that is encrypted with the previous secret. The new
 * secret is the configured password_secret. The previous one is read from the previous_password_secret setting or, if
 * that is not set, from the console or the first line of the standard input.
 */
@Command(name = "rotate-password-secret", description = "Re-encrypts all values in MongoDB, encrypted with the previous "
        + "password_secret, with the configured password_secret. All Graylog servers and Data Nodes must be stopped.")
public class RotatePasswordSecretCommand extends AbstractNodeCommand {
    static final CommandLineConsole.Prompt PREVIOUS_SECRET_PROMPT = prompt("Previous password_secret: ");
    static final String BACKUP_WARNING = "WARNING: Make sure you have a backup of MongoDB, taken after all nodes were "
            + "stopped. Keep the previous password_secret with it: values that this command doesn't know, for example of "
            + "third-party plugins, stay encrypted with it.";
    static final String REMOVE_PREVIOUS_SECRET_HINT = "Remove previous_password_secret from the configuration, it is not "
            + "needed anymore.";

    @Option(name = "--dry-run", description = "Only report the values that would be re-encrypted, change nothing.")
    private boolean dryRun = false;

    @Option(name = "--force", description = "Rotate even if users with legacy SHA-1 password hashes exist, "
            + "which can't log in afterwards, or the previous password_secret can't be verified, because Graylog hasn't "
            + "stored a check of the password_secret yet.")
    private boolean force = false;

    public RotatePasswordSecretCommand() {
        super("rotate-password-secret", new RotationConfiguration());
    }

    @VisibleForTesting
    RotatePasswordSecretCommand(boolean dryRun, boolean force) {
        this();
        this.dryRun = dryRun;
        this.force = force;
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
        System.exit(execute(new SystemConsole(), injector.getInstance(PasswordSecretRotation.class),
                ((RotationConfiguration) configuration).previousPasswordSecret));
    }

    /**
     * @param configuredPreviousSecret the previous_password_secret setting, the console asks for it if it isn't set
     * @return the exit code
     */
    int execute(CommandLineConsole console, PasswordSecretRotation rotation, @Nullable String configuredPreviousSecret) {
        if (!dryRun) {
            // Before anything else, so that there is still time to stop the command
            console.printLine(BACKUP_WARNING);
        }
        final String previousSecret;
        if (configuredPreviousSecret != null) {
            previousSecret = configuredPreviousSecret;
        } else {
            final char[] secret = console.readPassword(PREVIOUS_SECRET_PROMPT);
            if (secret == null) {
                console.printLine("ERROR: Set previous_password_secret in the configuration or enter it when prompted.");
                return 1;
            }
            previousSecret = new String(secret);
        }
        try {
            rotation.run(previousSecret, dryRun, force, System.out);
        } catch (PasswordSecretRotation.RotationException e) {
            console.printLine(f("ERROR: %s", e.getMessage()));
            return 1;
        }
        if (configuredPreviousSecret != null && !dryRun) {
            console.printLine(REMOVE_PREVIOUS_SECRET_HINT);
        }
        return 0;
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
