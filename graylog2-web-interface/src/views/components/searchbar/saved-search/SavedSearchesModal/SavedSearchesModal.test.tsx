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
import React from 'react';
import { render, screen, waitFor } from 'wrappedTestingLibrary';
import userEvent from '@testing-library/user-event';
import Immutable from 'immutable';
import type { Permission } from 'graylog-web-plugin/plugin';

import asMock from 'helpers/mocking/AsMock';
import View from 'views/logic/views/View';
import ViewLoaderContext from 'views/logic/ViewLoaderContext';
import useUpdateUserLayoutPreferences from 'components/common/EntityDataTable/hooks/useUpdateUserLayoutPreferences';
import { adminUser } from 'fixtures/users';
import useCurrentUser from 'hooks/useCurrentUser';
import useScopePermissions from 'hooks/useScopePermissions';
import useWindowConfirmMock from 'helpers/mocking/useWindowConfirmMock';
import { fetchSavedSearches } from 'views/hooks/useSavedSearches';

import SavedSearchesModal from './SavedSearchesModal';

const createPaginatedSearches = (count = 1) => {
  const views: Array<View> = [];

  if (count > 0) {
    // eslint-disable-next-line no-plusplus
    for (let i = 0; i < count; i++) {
      views.push(View.builder().id(`search-id-${i}`).title(`search-title-${i}`).description('desc').build());
    }
  }

  return {
    pagination: {
      total: count,
      page: count > 0 ? count : 0,
      perPage: 5,
      count,
    },
    attributes: [
      {
        id: 'title',
        title: 'Title',
        sortable: true,
        type: 'STRING' as const,
      },
      {
        id: 'description',
        title: 'Description',
        sortable: true,
        type: 'STRING' as const,
      },
      {
        id: 'favorite',
        title: 'Favorite',
        sortable: true,
        type: 'STRING' as const,
      },
    ],
    list: views,
  };
};

jest.mock('views/hooks/useSavedSearches', () => ({
  ...jest.requireActual('views/hooks/useSavedSearches'),
  fetchSavedSearches: jest.fn(),
}));

jest.mock('components/common/EntityDataTable/hooks/useUserLayoutPreferences');
jest.mock('components/common/EntityDataTable/hooks/useUpdateUserLayoutPreferences');
jest.mock('hooks/useCurrentUser');
jest.mock('hooks/useScopePermissions');

describe('SavedSearchesModal', () => {
  useWindowConfirmMock();
  const defaultPaginatedSearches = createPaginatedSearches();

  beforeEach(() => {
    asMock(fetchSavedSearches).mockResolvedValue(defaultPaginatedSearches);
    asMock(useUpdateUserLayoutPreferences).mockReturnValue({
      mutateAsync: () => Promise.resolve(),
      resetAsync: () => Promise.resolve(),
    });
    asMock(useCurrentUser).mockReturnValue(adminUser);
    asMock(useScopePermissions).mockReturnValue({
      loadingScopePermissions: false,
      scopePermissions: { is_mutable: true, is_deletable: true },
      checkPermissions: () => true,
    });
  });

  describe('render the SavedSearchesModal', () => {
    it('should render empty', async () => {
      asMock(fetchSavedSearches).mockResolvedValue(createPaginatedSearches(0));

      render(
        <SavedSearchesModal
          toggleModal={() => {}}
          deleteSavedSearch={() => Promise.resolve()}
          activeSavedSearchId="search-id-0"
        />,
      );

      await screen.findByText(/No saved searches have been found./i);
    });

    it('should render with views', async () => {
      asMock(fetchSavedSearches).mockResolvedValue(createPaginatedSearches(2));

      render(
        <SavedSearchesModal
          toggleModal={() => {}}
          deleteSavedSearch={() => Promise.resolve()}
          activeSavedSearchId="search-id-0"
        />,
      );

      await screen.findByText('search-title-0');
      await screen.findByText('search-title-1');
    });

    it('should handle toggle modal', async () => {
      const onToggleModal = jest.fn();
      const { getByText } = render(
        <SavedSearchesModal
          toggleModal={onToggleModal}
          deleteSavedSearch={() => Promise.resolve()}
          activeSavedSearchId="search-id-0"
        />,
      );

      await screen.findByText('search-title-0');

      const cancel = getByText('Cancel');

      await userEvent.click(cancel);

      expect(onToggleModal).toHaveBeenCalledTimes(1);
    });

    it('should call `onDelete` if saved search is deleted', async () => {
      const onDelete = jest.fn(() => Promise.resolve());

      render(
        <SavedSearchesModal toggleModal={() => {}} deleteSavedSearch={onDelete} activeSavedSearchId="search-id-0" />,
      );

      await screen.findByText('search-title-0');
      const deleteBtn = screen.getByTitle('Delete search search-title-0');

      await userEvent.click(deleteBtn);

      expect(window.confirm).toHaveBeenCalledTimes(1);

      await waitFor(() => expect(onDelete).toHaveBeenCalledTimes(1));
    });

    it('should call load function from context', async () => {
      const onLoad = jest.fn(() => new Promise(() => {}));

      render(
        <ViewLoaderContext.Provider value={onLoad}>
          <SavedSearchesModal
            toggleModal={() => {}}
            deleteSavedSearch={() => Promise.resolve()}
            activeSavedSearchId="search-id-0"
          />
        </ViewLoaderContext.Provider>,
      );

      const listItem = await screen.findByText('search-title-0');

      await userEvent.click(listItem);

      expect(onLoad).toHaveBeenCalledTimes(1);
    });

    it('should not display delete action for saved search when user is missing required permissions', async () => {
      const currentUser = adminUser
        .toBuilder()
        .permissions(Immutable.List<Permission>([`view:read:${defaultPaginatedSearches.list[0].id}`]))
        .build();
      asMock(useCurrentUser).mockReturnValue(currentUser);

      render(
        <SavedSearchesModal toggleModal={() => {}} deleteSavedSearch={jest.fn()} activeSavedSearchId="search-id-0" />,
      );

      await screen.findByText('search-title-0');

      expect(screen.queryByTitle('Delete search search-title-0')).not.toBeInTheDocument();
    });

    it('should not display delete action for saved search when user can edit but not delete it', async () => {
      const searchId = defaultPaginatedSearches.list[0].id;
      const currentUser = adminUser
        .toBuilder()
        .permissions(Immutable.List<Permission>([`view:read:${searchId}`, `view:edit:${searchId}`]))
        .build();
      asMock(useCurrentUser).mockReturnValue(currentUser);

      render(
        <SavedSearchesModal toggleModal={() => {}} deleteSavedSearch={jest.fn()} activeSavedSearchId="search-id-0" />,
      );

      await screen.findByText('search-title-0');

      expect(screen.queryByTitle('Delete search search-title-0')).not.toBeInTheDocument();
    });

    it('should not display delete action for saved search with an immutable scope', async () => {
      asMock(useScopePermissions).mockReturnValue({
        loadingScopePermissions: false,
        scopePermissions: { is_mutable: false, is_deletable: false },
        checkPermissions: () => false,
      });

      render(
        <SavedSearchesModal toggleModal={() => {}} deleteSavedSearch={jest.fn()} activeSavedSearchId="search-id-0" />,
      );

      await screen.findByText('search-title-0');

      expect(screen.queryByTitle('Delete search search-title-0')).not.toBeInTheDocument();
    });

    it('should update layout setting when changing page size', async () => {
      const updateTableLayout = jest.fn();
      const resetTableLayout = jest.fn();

      asMock(useUpdateUserLayoutPreferences).mockReturnValue({
        mutateAsync: updateTableLayout,
        resetAsync: resetTableLayout,
      });

      render(
        <SavedSearchesModal
          toggleModal={() => {}}
          deleteSavedSearch={() => Promise.resolve()}
          activeSavedSearchId="search-id-0"
        />,
      );

      const pageSizeDropdown = await screen.findByRole('button', {
        name: /configure page size/i,
      });

      await userEvent.click(pageSizeDropdown);

      const pageSizeOption = await screen.findByRole('menuitem', {
        name: /100/i,
      });

      await userEvent.click(pageSizeOption);

      expect(updateTableLayout).toHaveBeenCalledTimes(1);
      expect(updateTableLayout).toHaveBeenCalledWith({ perPage: 100 });
    });
  });
});
