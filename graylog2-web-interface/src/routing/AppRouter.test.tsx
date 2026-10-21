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
import { useContext } from 'react';
import * as Immutable from 'immutable';
import { renderUnwrapped as render, screen } from 'wrappedTestingLibrary';
import DefaultProviders from 'DefaultProviders';
import type { RouteObject } from 'react-router-dom';
import { createBrowserRouter, createMemoryRouter } from 'react-router-dom';
import { defaultUser } from 'defaultMockValues';
import type { PluginExports, Permission } from 'graylog-web-plugin/plugin';
import { dataRouterFuture } from 'reactRouterFutureFlags';

import CurrentUserContext from 'contexts/CurrentUserContext';
import type User from 'logic/users/User';
import mockComponent from 'helpers/mocking/MockComponent';
import asMock from 'helpers/mocking/AsMock';
import usePluginEntities from 'hooks/usePluginEntities';
import AppConfig from 'util/AppConfig';
import GlobalContextProviders from 'contexts/GlobalContextProviders';
import HotkeysProvider from 'contexts/HotkeysProvider';
import DefaultQueryClientProvider from 'contexts/DefaultQueryClientProvider';
import mockManagedConfigurationApi from 'components/datanode/configuration/__tests__/mockManagedConfigurationApi';

import AppRouter from './AppRouter';
import RoutePaths from './Routes';

jest.mock('components/throughput/GlobalThroughput', () => mockComponent('GlobalThroughput'));
jest.mock('components/layout/Footer', () => mockComponent('Footer'));

// To prevent exceptions from getting swallowed
jest.mock('components/errors/RouterErrorBoundary', () => mockComponent('RouterErrorBoundary'));

jest.mock('pages/StartPage', () => () => <>This is the start page</>);
jest.mock('hooks/usePluginEntities');
jest.mock('routing/request');
jest.mock('contexts/GlobalContextProviders', () => jest.fn(({ children }: React.PropsWithChildren<{}>) => children));

jest.mock('react-router-dom', () => ({
  ...jest.requireActual('react-router-dom'),
  createBrowserRouter: jest.fn(),
}));

jest.mock('components/navigation/NotificationBadge', () => () => null);

const AppRouterWithContext = ({ currentUser = defaultUser }: { currentUser?: User }) => (
  <HotkeysProvider>
    <DefaultQueryClientProvider>
      <DefaultProviders>
        <CurrentUserContext.Provider value={currentUser}>
          <AppRouter />
        </CurrentUserContext.Provider>
      </DefaultProviders>
    </DefaultQueryClientProvider>
  </HotkeysProvider>
);

const userWithPermissions = (permissions: Array<Permission>) =>
  defaultUser.toBuilder().permissions(Immutable.List(permissions)).build();

const setInitialPath = (path: string) => {
  asMock(createBrowserRouter).mockImplementation((routes: RouteObject[]) =>
    createMemoryRouter(routes, {
      initialEntries: [path],
      future: dataRouterFuture,
    }),
  );
};

const mockRoutes = (routes: PluginExports['routes']) => {
  const pluginExports: PluginExports = {
    routes,
  };
  asMock(usePluginEntities).mockImplementation((key: 'routes'): PluginExports['routes'] => pluginExports[key] ?? []);
};

describe('AppRouter', () => {
  beforeEach(() => {
    mockManagedConfigurationApi();
    asMock(AppConfig.isCloud).mockReturnValue(false);
    asMock(AppConfig.isFeatureEnabled).mockReturnValue(false);
    asMock(usePluginEntities).mockReturnValue([]);
    asMock(createBrowserRouter).mockImplementation((routes: RouteObject[]) =>
      createMemoryRouter(routes, { future: dataRouterFuture }),
    );
  });

  it('routes to Getting Started Page for `/` or empty location', async () => {
    render(<AppRouterWithContext />);

    await screen.findByText('This is the start page');
  });

  it('renders a not found page for unknown URLs', async () => {
    setInitialPath('/this-url-is-not-registered-and-should-never-be');
    render(<AppRouterWithContext />);

    await screen.findByText('Page not found');
  });

  it('routes the Data Node Configuration tab under Cluster and preserves its selected section', async () => {
    setInitialPath(`${RoutePaths.SYSTEM.CLUSTER.DATANODE_CONFIGURATION}/storage-and-capacity`);
    render(<AppRouterWithContext />);

    await screen.findByRole('heading', { name: 'Data Node Configuration' });
    await screen.findByRole('spinbutton', { name: 'Stop allocating shards at (% disk used)' });
    expect(screen.getByRole('link', { name: 'Storage and Capacity' })).toHaveAttribute('aria-current', 'page');
  });

  it('does not expose Data Node Configuration in Cloud', async () => {
    asMock(AppConfig.isCloud).mockReturnValue(true);
    setInitialPath(RoutePaths.SYSTEM.CLUSTER.DATANODE_CONFIGURATION);
    render(<AppRouterWithContext />);

    await screen.findByText('Page not found');
  });

  describe('plugin routes', () => {
    it('renders simple plugin routes', async () => {
      mockRoutes([{ component: () => <span>Hey there!</span>, path: '/a-plugin-route' }]);
      setInitialPath('/a-plugin-route');
      const { findByText } = render(<AppRouterWithContext />);

      await findByText('Hey there!');
    });

    it('renders null-parent component plugin routes without application chrome', async () => {
      mockRoutes([{ parentComponent: null, component: () => <span>Hey there!</span>, path: '/without-chrome' }]);

      setInitialPath('/without-chrome');
      const { findByText, queryByTitle } = render(<AppRouterWithContext />);

      await findByText('Hey there!');

      expect(queryByTitle('Graylog Logo')).toBeNull();
    });

    it('does not render plugin route when required feature flag is not enabled', async () => {
      mockRoutes([
        { component: () => <span>Hey there!</span>, path: '/a-plugin-route', requiredFeatureFlag: 'a_feature_flag' },
      ]);
      setInitialPath('/a-plugin-route');
      render(<AppRouterWithContext />);

      await screen.findByText('Page not found');

      expect(screen.queryByText('Hey there!')).not.toBeInTheDocument();
    });

    it('render plugin route when required feature flag is enabled', async () => {
      asMock(AppConfig.isFeatureEnabled).mockReturnValue(true);
      mockRoutes([
        { component: () => <span>Hey there!</span>, path: '/a-plugin-route', requiredFeatureFlag: 'a_feature_flag' },
      ]);
      setInitialPath('/a-plugin-route');
      const { findByText } = render(<AppRouterWithContext />);

      await findByText('Hey there!');
    });

    it('renders plugin route when user has the required permissions', async () => {
      mockRoutes([{ component: () => <span>Hey there!</span>, path: '/a-plugin-route', permissions: 'streams:read' }]);
      setInitialPath('/a-plugin-route');
      render(<AppRouterWithContext currentUser={userWithPermissions(['streams:read'])} />);

      await screen.findByText('Hey there!');
    });

    it('renders missing permissions page when user lacks the required permissions', async () => {
      mockRoutes([{ component: () => <span>Hey there!</span>, path: '/a-plugin-route', permissions: 'streams:read' }]);
      setInitialPath('/a-plugin-route');
      render(<AppRouterWithContext currentUser={userWithPermissions(['streams:edit'])} />);

      await screen.findByText('Missing Permissions');

      expect(screen.queryByText('Hey there!')).not.toBeInTheDocument();
      expect(screen.getAllByRole('contentinfo')).toHaveLength(1);
    });

    it('requires all permissions declared for a plugin route', async () => {
      mockRoutes([
        {
          component: () => <span>Hey there!</span>,
          path: '/a-plugin-route',
          permissions: ['streams:read', 'streams:edit'],
        },
      ]);
      setInitialPath('/a-plugin-route');
      render(<AppRouterWithContext currentUser={userWithPermissions(['streams:read'])} />);

      await screen.findByText('Missing Permissions');

      expect(screen.queryByText('Hey there!')).not.toBeInTheDocument();
    });

    it('renders missing permissions page for null-parent component plugin routes', async () => {
      mockRoutes([
        {
          parentComponent: null,
          component: () => <span>Hey there!</span>,
          path: '/without-chrome',
          permissions: 'streams:read',
        },
      ]);
      setInitialPath('/without-chrome');
      render(<AppRouterWithContext currentUser={userWithPermissions([])} />);

      await screen.findByText('Missing Permissions');

      expect(screen.queryByText('Hey there!')).not.toBeInTheDocument();
    });

    it('renders null-parent component plugin wrapped in global providers', async () => {
      const TestContext = React.createContext(undefined);
      asMock(GlobalContextProviders).mockImplementation(({ children }: React.PropsWithChildren<{}>) => (
        <TestContext.Provider value={42}>{children}</TestContext.Provider>
      ));

      const TestComponent = () => {
        const contextValue = useContext(TestContext);

        return <span>Current context value is {contextValue}</span>;
      };

      mockRoutes([{ parentComponent: null, component: TestComponent, path: '/test' }]);

      setInitialPath('/test');
      const { findByText } = render(<AppRouterWithContext />);

      await findByText('Current context value is 42');
    });
  });
});
