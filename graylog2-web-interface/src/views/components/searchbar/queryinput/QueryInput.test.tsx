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
import * as React from 'react';
import { render, waitFor } from 'wrappedTestingLibrary';

import { removeUnbundledCommands } from 'components/common/webpack-resolver';
import HotkeysProvider from 'contexts/HotkeysProvider';

import QueryInput from './QueryInput';

jest.mock('components/common/webpack-resolver', () => ({ removeUnbundledCommands: jest.fn() }));

describe('QueryInput', () => {
  it('removes commands for modes, themes and key bindings which are not bundled', async () => {
    render(
      <HotkeysProvider>
        <QueryInput
          name="query"
          value=""
          onChange={() => Promise.resolve('')}
          onExecute={() => {}}
          validate={() => Promise.resolve({})}
          completer={{ getCompletions: () => {} }}
        />
      </HotkeysProvider>,
    );

    await waitFor(() => expect(removeUnbundledCommands).toHaveBeenCalled());
  });
});
