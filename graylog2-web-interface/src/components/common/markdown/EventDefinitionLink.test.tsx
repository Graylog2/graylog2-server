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
import RightSidebarContext from 'contexts/RightSidebarContext';
import { rightSidebarContext } from 'fixtures/rightSidebarContext';
import usePermissions from 'hooks/usePermissions';
import viewsBindings from 'views/bindings';

import EventDefinitionLink from './EventDefinitionLink';

jest.mock('hooks/usePermissions');

const EVENT_DEFINITION_ID = '5cdab2293d27467fbe9e8a72';

const openSidebar = jest.fn();

const WithSidebar = ({ children }: React.PropsWithChildren) => (
  <RightSidebarContext.Provider value={rightSidebarContext({ openSidebar })}>{children}</RightSidebarContext.Provider>
);

const permitted = (...permissions: Array<string>) =>
  asMock(usePermissions).mockReturnValue({
    isPermitted: (permission) => permissions.includes(permission as string),
    isAnyPermitted: () => false,
    isAdmin: false,
  } as ReturnType<typeof usePermissions>);

const SUT = () => (
  <WithSidebar>
    <EventDefinitionLink id={EVENT_DEFINITION_ID}>Brute force</EventDefinitionLink>
  </WithSidebar>
);

describe('EventDefinitionLink', () => {
  it('opens the event definition in the sidebar', async () => {
    permitted(`eventdefinitions:read:${EVENT_DEFINITION_ID}`);
    render(<SUT />);

    await userEvent.click(await screen.findByRole('link', { name: 'Brute force' }));

    expect(openSidebar).toHaveBeenCalledWith(
      expect.objectContaining({ props: { alertId: undefined, definitionId: EVENT_DEFINITION_ID } }),
    );
    expect(viewsBindings['sidebar.components'].map(({ key }) => key)).toContain(
      openSidebar.mock.calls[0][0].componentKey,
    );
  });

  it('shows the text to users who may not read the event definition', async () => {
    permitted();
    render(<SUT />);

    await screen.findByText('Brute force');

    expect(screen.queryByRole('link')).not.toBeInTheDocument();
  });
});
