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
import ace from 'ace-builds';

// Extensions Ace loads on demand, e.g. the search box on Ctrl+F.
ace.config.setModuleLoader('ace/ext/error_marker', () => import('ace-builds/src-noconflict/ext-error_marker'));
ace.config.setModuleLoader('ace/ext/prompt', () => import('ace-builds/src-noconflict/ext-prompt'));
ace.config.setModuleLoader('ace/ext/searchbox', () => import('ace-builds/src-noconflict/ext-searchbox'));

// These commands offer modes, themes and key bindings that are not bundled.
export const removeUnbundledCommands = (editor: { commands: { removeCommand: (name: string) => void } }) => {
  ['showSettingsMenu', 'modeSelect'].forEach((name) => editor.commands.removeCommand(name));
};
