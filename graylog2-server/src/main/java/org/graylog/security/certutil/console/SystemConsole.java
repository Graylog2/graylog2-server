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
package org.graylog.security.certutil.console;

import org.apache.commons.io.input.CloseShieldInputStream;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

/**
 * This is a wrapper around System.console, which is not available inside IDE. Additionally, the CommandLineConsole
 * interface makes the testing easier, with implementation that can expect prompts and deliver preconfigured values
 */
public class SystemConsole implements CommandLineConsole {

    @Override
    public String readLine(CommandLineConsole.Prompt prompt) {
        if (System.console() != null) {
            return System.console().readLine(prompt.question());
        } else {
            printLine(String.format(Locale.ROOT, prompt.question()));
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(
                            CloseShieldInputStream.wrap(System.in), //prevent closing System.in
                            StandardCharsets.UTF_8))
            ) {
                return reader.readLine();
            } catch (IOException e) {
                throw new ConsoleException(e);
            }
        }
    }

    @Override
    public char[] readPassword(CommandLineConsole.Prompt prompt) {
        if (System.console() != null) {
            return System.console().readPassword(prompt.question());
        } else {
            final String line = readLine(prompt);
            return line == null ? null : line.toCharArray();
        }
    }

    @Override
    public void printLine(String line) {
        System.out.println(line);
    }
}
