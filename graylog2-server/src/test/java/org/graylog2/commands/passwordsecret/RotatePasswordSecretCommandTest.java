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

import org.graylog.security.certutil.console.TestableConsole;
import org.junit.jupiter.api.Test;

import java.io.PrintStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.graylog2.commands.passwordsecret.RotatePasswordSecretCommand.BACKUP_WARNING;
import static org.graylog2.commands.passwordsecret.RotatePasswordSecretCommand.PREVIOUS_SECRET_PROMPT;
import static org.graylog2.commands.passwordsecret.RotatePasswordSecretCommand.REMOVE_PREVIOUS_SECRET_HINT;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

class RotatePasswordSecretCommandTest {
    private static final String PROMPTED = "<prompted for the previous password_secret>";

    private final PasswordSecretRotation rotation = mock(PasswordSecretRotation.class);

    @Test
    void warnsAboutBackupsBeforeAskingForThePreviousSecret() {
        final TestableConsole console = console().register(PREVIOUS_SECRET_PROMPT, "previous-secret");

        assertThat(new RotatePasswordSecretCommand(false, false).execute(console, rotation, null)).isZero();

        assertThat(console.getOutput()).containsExactly(BACKUP_WARNING, PROMPTED);
        verify(rotation).run("previous-secret", false, false, System.out);
    }

    @Test
    void dryRunDoesNotWarnAboutBackups() {
        final TestableConsole console = console().register(PREVIOUS_SECRET_PROMPT, "previous-secret");

        assertThat(new RotatePasswordSecretCommand(true, true).execute(console, rotation, null)).isZero();

        assertThat(console.getOutput()).containsExactly(PROMPTED);
        verify(rotation).run("previous-secret", true, true, System.out);
    }

    @Test
    void usesTheConfiguredPreviousSecretWithoutAsking() {
        final TestableConsole console = console();

        assertThat(new RotatePasswordSecretCommand(false, false).execute(console, rotation, "configured-secret")).isZero();

        assertThat(console.getOutput()).containsExactly(BACKUP_WARNING, REMOVE_PREVIOUS_SECRET_HINT);
        verify(rotation).run("configured-secret", false, false, System.out);
    }

    @Test
    void dryRunWithTheConfiguredPreviousSecretKeepsIt() {
        final TestableConsole console = console();

        assertThat(new RotatePasswordSecretCommand(true, false).execute(console, rotation, "configured-secret")).isZero();

        assertThat(console.getOutput()).isEmpty();
    }

    @Test
    void failsWithoutPreviousSecret() {
        final TestableConsole console = new TestableConsole() {
            @Override
            public char[] readPassword(Prompt prompt) {
                return null;
            }
        }.silent();

        assertThat(new RotatePasswordSecretCommand(false, false).execute(console, rotation, null)).isEqualTo(1);

        assertThat(console.getOutput()).last().asString().startsWith("ERROR:");
        verifyNoInteractions(rotation);
    }

    @Test
    void reportsAFailedRotation() {
        doThrow(new PasswordSecretRotation.RotationException("Nodes are running."))
                .when(rotation).run(anyString(), anyBoolean(), anyBoolean(), any(PrintStream.class));
        final TestableConsole console = console();

        assertThat(new RotatePasswordSecretCommand(false, false).execute(console, rotation, "configured-secret")).isEqualTo(1);

        assertThat(console.getOutput()).containsExactly(BACKUP_WARNING, "ERROR: Nodes are running.");
    }

    /**
     * Records the prompt for the previous secret in the output, to check the order of output and prompt.
     */
    private static TestableConsole console() {
        return new TestableConsole() {
            @Override
            public char[] readPassword(Prompt prompt) {
                getOutput().add(PROMPTED);
                return super.readPassword(prompt);
            }
        }.silent();
    }
}
