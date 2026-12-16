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
import { render, screen } from 'wrappedTestingLibrary';
import userEvent from '@testing-library/user-event';

import { asMock } from 'helpers/mocking';
import useScopePermissions from 'hooks/useScopePermissions';
import useSelectedEntities from 'components/common/EntityDataTable/hooks/useSelectedEntities';
import { copyEventDefinition } from 'components/event-definitions/hooks/useEventDefinitions';
import { simpleEventDefinition } from 'fixtures/eventDefinition';

import EventDefinitionActions from './EventDefinitionActions';

jest.mock('hooks/useScopePermissions');
jest.mock('components/common/EntityDataTable/hooks/useSelectedEntities');
jest.mock('components/event-definitions/hooks/useEventDefinitions', () => ({
  ...jest.requireActual('components/event-definitions/hooks/useEventDefinitions'),
  copyEventDefinition: jest.fn(),
}));

describe('EventDefinitionActions', () => {
  beforeEach(() => {
    asMock(useScopePermissions).mockReturnValue({
      loadingScopePermissions: false,
      scopePermissions: { is_mutable: true, is_deletable: true },
      checkPermissions: () => true,
    });
    asMock(useSelectedEntities).mockReturnValue({
      selectedEntities: [],
      setSelectedEntities: () => {},
      selectEntity: () => {},
      deselectEntity: () => {},
      toggleEntitySelect: () => {},
      isSomeRowsSelected: false,
      isAllRowsSelected: false,
    });
  });

  it('disables the confirm button while the copy request is running', async () => {
    asMock(copyEventDefinition).mockReturnValue(new Promise(() => {}));

    render(<EventDefinitionActions eventDefinition={simpleEventDefinition} />);

    await userEvent.click(await screen.findByRole('button', { name: /more/i }));
    await userEvent.click(await screen.findByRole('menuitem', { name: /duplicate/i }));

    const confirmButton = await screen.findByRole('button', { name: /confirm/i });
    await userEvent.click(confirmButton);
    await userEvent.click(confirmButton);

    expect(copyEventDefinition).toHaveBeenCalledTimes(1);
    expect(confirmButton).toBeDisabled();
  });

  it('keeps the confirm dialog open on Escape while the copy request is running', async () => {
    asMock(copyEventDefinition).mockReturnValue(new Promise(() => {}));

    render(<EventDefinitionActions eventDefinition={simpleEventDefinition} />);

    await userEvent.click(await screen.findByRole('button', { name: /more/i }));
    await userEvent.click(await screen.findByRole('menuitem', { name: /duplicate/i }));
    await userEvent.click(await screen.findByRole('button', { name: /confirm/i }));
    await userEvent.keyboard('{Escape}');

    expect(screen.getByRole('button', { name: /submitting/i })).toBeDisabled();
  });
});
