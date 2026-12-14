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
import { defaultUser } from 'defaultMockValues';

import Welcome from 'components/welcome/Welcome';
import { asMock } from 'helpers/mocking';
import useLastOpened from 'components/welcome/hooks/useLastOpened';
import useFavoriteItems from 'components/welcome/hooks/useFavoriteItems';
import useRecentActivity from 'components/welcome/hooks/useRecentActivity';
import useCurrentUser from 'hooks/useCurrentUser';
import usePluginEntities from 'hooks/usePluginEntities';
import readClusterConfig from 'logic/cluster-config/readClusterConfig';

jest.mock('components/content-stream/ContentStreamSection', () => 'content-stream-section');
jest.mock('components/welcome/WelcomeMetricsSection', () => () => 'Welcome metrics section');
jest.mock('logic/cluster-config/readClusterConfig', () => jest.fn());

jest.mock('components/welcome/hooks/useLastOpened', () =>
  jest.fn(() => ({
    data: {
      lastOpened: [
        { grn: 'grn::::dashboard:1', title: 'Title 1' },
        {
          grn: 'grn::::search:2',
          title: 'Title 2',
        },
      ],
      per_page: 5,
      page: 1,
      count: 0,
      total: 0,
    },
    isFetching: false,
  })),
);

jest.mock('components/welcome/hooks/useFavoriteItems', () =>
  jest.fn(() => ({
    data: {
      favorites: [
        { grn: 'grn::::dashboard:4', title: 'Title 4' },
        {
          grn: 'grn::::dashboard:3',
          title: 'Title 3',
        },
      ],
      per_page: 5,
      page: 1,
      count: 0,
      total: 0,
    },
    isFetching: false,
  })),
);

jest.mock('components/welcome/hooks/useRecentActivity', () =>
  jest.fn(() => ({
    data: {
      recentActivity: [
        {
          id: '5',
          activityType: 'share',
          itemGrn: 'grn::::dashboard:5',
          itemTitle: 'Title 5',
          timestamp: '2022-01-01',
        },
        {
          id: '6',
          activityType: 'deleted',
          itemGrn: 'grn::::search:6',
          itemTitle: 'Title 6',
          timestamp: '2022-01-03',
        },
      ],
      per_page: 5,
      page: 1,
      count: 0,
      total: 0,
    },
    isFetching: false,
  })),
);

jest.mock('hooks/useCurrentUser');
jest.mock('hooks/usePluginEntities');

describe('Welcome', () => {
  beforeEach(() => {
    asMock(useCurrentUser).mockReturnValue(defaultUser);
    asMock(usePluginEntities).mockReturnValue([]);
    asMock(readClusterConfig).mockResolvedValue({ disable_metrics: false });
  });

  describe('metrics', () => {
    it('shows metrics when they are enabled', async () => {
      render(<Welcome />);

      await screen.findByText('Welcome metrics section');
    });

    it('hides metrics while the welcome page config is loading', async () => {
      asMock(readClusterConfig).mockReturnValue(new Promise(() => {}));

      render(<Welcome />);

      await waitFor(() =>
        expect(readClusterConfig).toHaveBeenCalledWith('org.graylog2.configuration.WelcomePageConfiguration'),
      );

      expect(screen.queryByText('Welcome metrics section')).not.toBeInTheDocument();
    });

    it('hides metrics when they are disabled', async () => {
      asMock(readClusterConfig).mockResolvedValue({ disable_metrics: true });

      render(<Welcome />);

      await waitFor(() => expect(readClusterConfig).toHaveBeenCalled());
      await screen.findByText(/last opened/i);

      expect(screen.queryByText('Welcome metrics section')).not.toBeInTheDocument();
    });
  });

  it('shows sections of plugins', async () => {
    asMock(usePluginEntities).mockImplementation((key) =>
      key === 'welcomePage.sections' ? [{ key: 'section', component: () => <span>Ask something</span> }] : [],
    );

    render(<Welcome />);

    await screen.findByText('Ask something');
  });

  describe('Last opened list', () => {
    it('Show items', async () => {
      render(<Welcome />);

      await screen.findByRole('link', {
        name: /Title 1/i,
      });

      await screen.findByRole('link', {
        name: /Title 2/i,
      });
    });

    it('Show no items', async () => {
      asMock(useLastOpened).mockImplementation(() => ({
        data: { lastOpened: [], page: 1, count: 0, total: 0, per_page: 5 },
        isFetching: false,
      }));

      render(<Welcome />);
      await screen.findByText(/You have not opened any searches\/dashboards yet/i);
    });
  });

  describe('Favorite items list', () => {
    it('Show items', async () => {
      render(<Welcome />);

      await screen.findByRole('link', {
        name: /Title 3/i,
      });

      await screen.findByRole('link', {
        name: /Title 4/i,
      });
    });

    it('Show no items', async () => {
      asMock(useFavoriteItems).mockImplementation(() => ({
        data: {
          favorites: [],
          page: 1,
          count: 0,
          total: 0,
          per_page: 5,
        },
        isFetching: false,
      }));

      render(<Welcome />);
      await screen.findByText(/You do not have any favorite items yet./i);
    });
  });

  describe('Recent activity list', () => {
    it('Show items', async () => {
      render(<Welcome />);

      await screen.findByRole('link', {
        name: /Title 5/i,
      });

      await screen.findByRole('link', {
        name: /Title 6/i,
      });
    });

    it('Show no items', async () => {
      asMock(useRecentActivity).mockImplementation(() => ({
        data: {
          recentActivity: [],
          page: 1,
          count: 0,
          total: 0,
          per_page: 5,
        },
        isFetching: false,
      }));

      render(<Welcome />);
      await screen.findByText(/There is no recent activity/i);
    });
  });
});
