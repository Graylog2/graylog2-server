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

import { render, waitFor, screen } from 'wrappedTestingLibrary';
import * as React from 'react';
import userEvent from '@testing-library/user-event';
import { PluginStore } from 'graylog-web-plugin/plugin';
import Immutable from 'immutable';
import type { Permission } from 'graylog-web-plugin/plugin';

import { asMock } from 'helpers/mocking';
import OriginalDashboardActions from 'views/components/dashboard/DashboardsOverview/DashboardActions';
import { simpleView } from 'views/test/ViewFixtures';
import useCurrentUser from 'hooks/useCurrentUser';
import useScopePermissions from 'hooks/useScopePermissions';
import { adminUser } from 'fixtures/users';
import useSelectedEntities from 'components/common/EntityDataTable/hooks/useSelectedEntities';
import type { ContextValue } from 'components/common/PaginatedEntityTable/TableFetchContext';
import TableFetchContext from 'components/common/PaginatedEntityTable/TableFetchContext';
import useWindowConfirmMock from 'helpers/mocking/useWindowConfirmMock';
import { deleteView } from 'views/api/views';

jest.mock('hooks/useCurrentUser');
jest.mock('hooks/useScopePermissions');
jest.mock('components/common/EntityDataTable/hooks/useSelectedEntities');

jest.mock('views/api/views', () => ({
  deleteView: jest.fn(() => Promise.resolve()),
}));

const mockContextValue = {
  refetch: jest.fn(),
  attributes: [],
  entityTableId: 'entity-table',
};

const DashboardActions = ({
  contextValue = undefined,
  ...props
}: React.ComponentProps<typeof OriginalDashboardActions> & { contextValue?: ContextValue }) => (
  <TableFetchContext.Provider value={contextValue ?? mockContextValue}>
    <OriginalDashboardActions {...props} />
  </TableFetchContext.Provider>
);

describe('DashboardActions', () => {
  const simpleDashboard = simpleView();
  const menuIsHidden = () => expect(screen.queryByRole('menu')).not.toBeInTheDocument();
  const renderSUT = (props: React.ComponentProps<typeof DashboardActions> = { dashboard: simpleDashboard }) =>
    render(<DashboardActions {...props} />);

  const clickDashboardAction = async (action: string) => {
    await userEvent.click(await screen.findByRole('button', { name: /more/i }));
    await userEvent.click(await screen.findByRole('menuitem', { name: action }));
    await waitFor(() => menuIsHidden());
  };

  useWindowConfirmMock();

  beforeEach(() => {
    asMock(useCurrentUser).mockReturnValue(adminUser);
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

  it('does not delete dashboard when user clicks cancel', async () => {
    asMock(window.confirm).mockReturnValue(false);

    renderSUT();

    await clickDashboardAction('Delete');

    await waitFor(() => expect(window.confirm).toHaveBeenCalledWith('Are you sure you want to delete "Foo"?'));

    expect(deleteView).not.toHaveBeenCalledWith(expect.objectContaining({ id: 'foo' }));
  });

  it('deletes dashboard when user confirms deletion', async () => {
    asMock(window.confirm).mockReturnValue(true);

    renderSUT();

    await clickDashboardAction('Delete');

    await waitFor(() => expect(window.confirm).toHaveBeenCalledWith('Are you sure you want to delete "Foo"?'));

    expect(deleteView).toHaveBeenCalledWith(expect.objectContaining({ id: 'foo' }));
  });

  it('does not display more actions dropdown when user has no permissions for deletion and there are no pluggable actions', async () => {
    const currentUser = adminUser
      .toBuilder()
      .permissions(Immutable.List<Permission>([`view:read:${simpleDashboard.id}`]))
      .build();
    asMock(useCurrentUser).mockReturnValue(currentUser);

    renderSUT();

    await screen.findByRole('button', { name: /share/i });

    expect(screen.queryByRole('button', { name: /'more'/i })).not.toBeInTheDocument();
  });

  it('does not offer deletion when user can edit but not delete the dashboard', async () => {
    const currentUser = adminUser
      .toBuilder()
      .permissions(
        Immutable.List<Permission>([`view:read:${simpleDashboard.id}`, `view:edit:${simpleDashboard.id}`]),
      )
      .build();
    asMock(useCurrentUser).mockReturnValue(currentUser);

    renderSUT();

    await userEvent.click(await screen.findByRole('button', { name: /more/i }));

    expect(screen.queryByRole('menuitem', { name: /delete/i })).not.toBeInTheDocument();
  });

  it('does not offer deletion for dashboards with an immutable scope', async () => {
    asMock(useScopePermissions).mockReturnValue({
      loadingScopePermissions: false,
      scopePermissions: { is_mutable: false, is_deletable: false },
      checkPermissions: () => false,
    });

    renderSUT({ dashboard: simpleDashboard.toBuilder().scope('ILLUMINATE').build() });

    await userEvent.click(await screen.findByRole('button', { name: /more/i }));

    expect(screen.queryByRole('menuitem', { name: /delete/i })).not.toBeInTheDocument();
  });

  describe('supports dashboard deletion hook', () => {
    const deletingDashboard = jest.fn(() => Promise.resolve(true));

    const plugin = {
      exports: {
        'views.hooks.confirmDeletingDashboard': [deletingDashboard],
      },
    };

    beforeEach(() => {
      PluginStore.register(plugin);
      asMock(deleteView).mockClear();
      asMock(deleteView).mockImplementation(() => Promise.resolve());
    });

    afterEach(() => {
      PluginStore.unregister(plugin);
    });

    it('triggers hook when deleting dashboard', async () => {
      renderSUT();

      await clickDashboardAction('Delete');

      await waitFor(() => expect(deleteView).toHaveBeenCalledWith(expect.objectContaining({ id: 'foo' })));

      expect(deletingDashboard).toHaveBeenCalledWith(simpleDashboard);
    });

    it('refreshes dashboard list after deletion', async () => {
      const contextValue = {
        ...mockContextValue,
        refetch: jest.fn(),
      };
      renderSUT({ dashboard: simpleDashboard, contextValue });

      await clickDashboardAction('Delete');

      await waitFor(() => expect(deleteView).toHaveBeenCalledWith(expect.objectContaining({ id: 'foo' })));

      expect(contextValue.refetch).toHaveBeenCalled();
    });

    it('does not delete dashboard when hook returns false', async () => {
      asMock(deletingDashboard).mockResolvedValue(false);

      renderSUT();

      await clickDashboardAction('Delete');

      await waitFor(() => expect(deletingDashboard).toHaveBeenCalledWith(simpleDashboard));

      expect(deleteView).not.toHaveBeenCalledWith(expect.objectContaining({ id: 'foo' }));
    });

    it('resorts to default behavior when hook returns `null`', async () => {
      asMock(deletingDashboard).mockReturnValue(null);
      asMock(window.confirm).mockReturnValue(true);

      renderSUT();

      await clickDashboardAction('Delete');

      await waitFor(() => expect(deletingDashboard).toHaveBeenCalledWith(simpleDashboard));

      expect(window.confirm).toHaveBeenCalledWith('Are you sure you want to delete "Foo"?');

      expect(deleteView).toHaveBeenCalledWith(expect.objectContaining({ id: 'foo' }));
    });

    it('resorts to default behavior when hook throws error', async () => {
      const error = Error('Boom!');
      asMock(deletingDashboard).mockImplementation(() => {
        throw error;
      });
      asMock(window.confirm).mockReturnValue(true);

      renderSUT();

      /* eslint-disable no-console */
      const oldConsoleTrace = console.trace;
      console.trace = jest.fn();

      await clickDashboardAction('Delete');

      await waitFor(() =>
        expect(console.trace).toHaveBeenCalledWith('Exception occurred in deletion confirmation hook: ', error),
      );
      console.trace = oldConsoleTrace;
      /* eslint-enable no-console */

      await waitFor(() => expect(deletingDashboard).toHaveBeenCalledWith(simpleDashboard));

      expect(window.confirm).toHaveBeenCalledWith('Are you sure you want to delete "Foo"?');

      expect(deleteView).toHaveBeenCalledWith(expect.objectContaining({ id: 'foo' }));
    });
  });
});
