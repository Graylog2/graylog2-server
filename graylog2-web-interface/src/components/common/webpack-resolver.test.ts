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

import { removeUnbundledCommands } from './webpack-resolver';

const loadModule = (name: string) =>
  new Promise((resolve) => {
    ace.config.loadModule(name, resolve);
  });

describe('webpack-resolver', () => {
  it.each(['ace/ext/error_marker', 'ace/ext/prompt', 'ace/ext/searchbox'])('loads %s', async (name) => {
    const module = await loadModule(name);

    expect(module).toEqual(expect.any(Object));
  });

  it('only leaves commands which load bundled modules', async () => {
    const net = ace.require('ace/lib/net');
    const loadScript = jest.spyOn(net, 'loadScript');
    const editor = ace.edit(document.createElement('div'));
    removeUnbundledCommands(editor);

    // These need arguments or only log a deprecation warning.
    const skipped = ['insertstring', 'openCommandPallete', 'paste'];

    Object.keys(editor.commands.byName)
      .filter((name) => !skipped.includes(name))
      .forEach((name) => editor.execCommand(name));

    await new Promise((resolve) => {
      setTimeout(resolve, 0);
    });

    expect(loadScript).not.toHaveBeenCalled();
  });
});
