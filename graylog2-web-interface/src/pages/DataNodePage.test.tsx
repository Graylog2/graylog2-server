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
import 'whatwg-fetch';
import React from 'react';
import { createMemoryRouter, RouterProvider } from 'react-router-dom';
import { act, renderUnwrapped, screen, waitFor } from 'wrappedTestingLibrary';
import userEvent from '@testing-library/user-event';
import DefaultProviders from 'DefaultProviders';
import DefaultQueryClientProvider from 'DefaultQueryClientProvider';
import { defaultUser } from 'defaultMockValues';
import { dataRouterFuture, routerProviderFuture } from 'reactRouterFutureFlags';

import { dataNodes } from 'fixtures/dataNodes';
import selectEvent from 'helpers/selectEvent';
import asMock from 'helpers/mocking/AsMock';
import useCurrentUser from 'hooks/useCurrentUser';
import useDataNode from 'components/datanode/hooks/useDataNode';
import { Link } from 'components/common';
import AppConfig from 'util/AppConfig';
import UserNotification from 'util/UserNotification';
import mockManagedConfigurationApi, {
  managedConfigurationResponse,
  sampleClusterConfiguration,
  sampleNodeConfiguration,
} from 'components/datanode/configuration/testing/mockManagedConfigurationApi';
import changeConfigurationField from 'components/datanode/configuration/testing/changeConfigurationField';
import managedConfigurationApi from 'components/datanode/configuration/managedConfigurationApi';
import RoutePaths from 'routing/Routes';

import DataNodePage from './DataNodePage';

jest.mock('hooks/useCurrentUser');
jest.mock('@graylog/server-api', () => ({
  SystemManagedConfiguration: { get: jest.fn(), update: jest.fn() },
  Datanode: { restartNode: jest.fn() },
  DataNodeRollingRestart: { start: jest.fn(), current: jest.fn() },
}));
jest.mock('components/datanode/hooks/useDataNode');
jest.mock('components/cluster-configuration/ClusterConfigurationPageNavigation', () => () => null);
jest.mock('components/datanode/DataNodeList/DataNodeActions', () => () => null);
jest.mock('components/datanode/DataNodeConfiguration/CertificateRenewal', () => ({ CertRenewalButton: () => null }));

const nodeId = dataNodes[0].node_id;
const otherNodeId = dataNodes[1].node_id;
const nodePath = RoutePaths.SYSTEM.CLUSTER.DATANODE_SHOW(nodeId);
const otherNodePath = RoutePaths.SYSTEM.CLUSTER.DATANODE_SHOW(otherNodeId);
const nodeSettingsSection = 'node-settings';
const cacheSizeName = 'indices.queries.cache.size';

const savedValueOf = async (name: string, id: string | null = null) => {
  const configuration = await managedConfigurationApi.get(id);

  return configuration.parameters.find((parameter) => parameter.name === name)?.value;
};

const renderPage = (section = nodeSettingsSection) => {
  const router = createMemoryRouter(
    [
      {
        path: `${RoutePaths.SYSTEM.CLUSTER.DATANODE_SHOW(':dataNodeId')}/*`,
        element: (
          <>
            <DataNodePage />
            <Link to={`${otherNodePath}/search`}>Other Data Node</Link>
            <Link to={`${nodePath}/search`}>First Data Node</Link>
          </>
        ),
      },
      { path: '/notfound', element: <h1>Page not found</h1> },
    ],
    {
      initialEntries: [section ? `${nodePath}/${section}` : nodePath],
      future: dataRouterFuture,
    },
  );
  renderUnwrapped(
    <DefaultQueryClientProvider>
      <DefaultProviders env="test">
        <RouterProvider router={router} future={routerProviderFuture} />
      </DefaultProviders>
    </DefaultQueryClientProvider>,
  );

  return router;
};

const getApplyButton = () => screen.getByRole('button', { name: /apply changes/i });

const save = async () => {
  await userEvent.click(getApplyButton());
  await waitFor(() => expect(getApplyButton()).toHaveTextContent(/^Apply changes$/));
  expect(getApplyButton()).toBeDisabled();
};

describe('DataNodePage configuration', () => {
  beforeEach(() => {
    mockManagedConfigurationApi([
      sampleClusterConfiguration,
      sampleNodeConfiguration(nodeId),
      sampleNodeConfiguration(otherNodeId),
    ]);
    asMock(useCurrentUser).mockReturnValue(defaultUser);
    asMock(AppConfig.gl2DevMode).mockReturnValue(false);
    asMock(useDataNode).mockImplementation((id) => ({
      data: {
        ...(dataNodes.find((node) => node.node_id === id) ?? dataNodes[0]),
        version_compatible: true,
        cluster_address: '',
        rest_api_address: '',
        action_queue: '',
        datanode_status: 'AVAILABLE',
      },
      isInitialLoading: false,
      error: null,
      refetch: jest.fn(),
    }));
  });

  afterEach(() => {
    jest.restoreAllMocks();
    jest.clearAllMocks();
  });

  describe('Rendering and navigation', () => {
    it('shows no certificate expiry when the node reports none', async () => {
      const details = asMock(useDataNode).getMockImplementation()(nodeId);
      asMock(useDataNode).mockReturnValue({ ...details, data: { ...details.data, cert_valid_until: null } });
      renderPage();

      await screen.findByRole('spinbutton', { name: 'OpenSearch JVM heap (GB)' });

      const terms = screen.getAllByRole('term');
      const certificateIndex = terms.findIndex((term) => term.textContent === 'Certificate valid until:');

      expect(certificateIndex).not.toBe(-1);
      expect(screen.getAllByRole('definition')[certificateIndex]).toHaveTextContent(/^-$/);
    });

    it('preserves node details and opens the first section the API returns', async () => {
      const router = renderPage('');

      expect(await screen.findByRole('spinbutton', { name: 'Indexing buffer size (% of heap)' })).toHaveValue(10);
      expect(router.state.location.pathname).toBe(`${nodePath}/indexing-and-recovery`);
      expect(screen.getByRole('heading', { name: `Data Nodes: ${dataNodes[0].hostname}` })).toBeInTheDocument();
      expect(screen.getByRole('link', { name: 'Indexing and Recovery' })).toHaveAttribute('aria-current', 'page');
      expect(screen.getByRole('link', { name: 'Search' })).toHaveAttribute('href', `${nodePath}/search`);
      expect(screen.queryByRole('alert')).not.toBeInTheDocument();
      expect(getApplyButton()).toBeDisabled();
      expect(getApplyButton()).toHaveAccessibleName('Apply changes');

      await userEvent.click(screen.getByRole('link', { name: 'Node Settings' }));

      const heap = await screen.findByRole('spinbutton', { name: 'OpenSearch JVM heap (GB)' });
      expect(heap).toHaveValue(2);
      expect(heap).toHaveAccessibleDescription(/opensearch_heap · Current source: This field/);
      expect(screen.getByRole('combobox', { name: 'Node roles' })).toBeInTheDocument();
    });

    it('shows only the selected section and keeps the section in the URL', async () => {
      const router = renderPage();
      await screen.findByRole('spinbutton', { name: 'OpenSearch JVM heap (GB)' });

      await userEvent.click(screen.getByRole('link', { name: 'Search' }));

      expect(await screen.findByLabelText('Maximum query clauses')).toHaveValue(32768);
      expect(screen.getByRole('spinbutton', { name: 'Query cache size (% of heap)' })).toHaveValue(10);
      expect(screen.queryByLabelText(/^OpenSearch JVM heap \(/)).not.toBeInTheDocument();
      expect(screen.getByRole('heading', { name: 'Search' })).toBeInTheDocument();
      expect(router.state.location.pathname).toBe(`${nodePath}/search`);

      await userEvent.click(screen.getByRole('link', { name: 'Indexing and Recovery' }));

      expect(await screen.findByRole('spinbutton', { name: 'Indexing buffer size (% of heap)' })).toHaveValue(10);
      expect(screen.getByRole('spinbutton', { name: 'Recovery bandwidth limit (MB/s)' })).toHaveValue(40);
      expect(router.state.location.pathname).toBe(`${nodePath}/indexing-and-recovery`);
    });
  });

  describe('Loading', () => {
    it('keeps the draft through a failed node details refresh', async () => {
      const router = renderPage();
      await changeConfigurationField('OpenSearch JVM heap', '4', 'GB');
      const details: ReturnType<typeof useDataNode> = asMock(useDataNode).mock.results[0].value;
      asMock(useDataNode).mockReturnValue({ ...details, error: new Error('Polling failed') });

      await act(async () => {
        await router.navigate(`${nodePath}/${nodeSettingsSection}?poll=failed`);
      });

      expect(screen.getByRole('heading', { name: `Data Nodes: ${dataNodes[0].hostname}` })).toBeInTheDocument();
      expect(screen.getByRole('spinbutton', { name: 'OpenSearch JVM heap (GB)' })).toHaveValue(4);
      expect(getApplyButton()).toBeEnabled();
    });
  });

  describe('Saving', () => {
    it('saves the heap size only for this node', async () => {
      const update = jest.spyOn(managedConfigurationApi, 'update');
      renderPage();

      await changeConfigurationField('OpenSearch JVM heap', '4', 'GB');
      await save();

      expect(getApplyButton()).toHaveAccessibleName('Apply changes');
      expect(update).toHaveBeenCalledWith({ opensearch_heap: '4g' }, nodeId);
      expect(await savedValueOf('opensearch_heap', nodeId)).toBe('4g');
      expect(await savedValueOf('opensearch_heap', otherNodeId)).toBe('2g');
    });

    it('saves a node setting and isolates cached values between nodes', async () => {
      const update = jest.spyOn(managedConfigurationApi, 'update');
      renderPage('search');

      expect(await screen.findByLabelText(/^Query cache size \(/)).toHaveValue(10);
      await changeConfigurationField('Query cache size', '15', '% of heap');
      await save();

      expect(update).toHaveBeenCalledWith({ [cacheSizeName]: '15%' }, nodeId);

      await userEvent.click(screen.getByRole('link', { name: 'Other Data Node' }));
      await waitFor(() => expect(screen.getByLabelText(/^Query cache size \(/)).toHaveValue(10));

      await userEvent.click(screen.getByRole('link', { name: 'First Data Node' }));
      await waitFor(() => expect(screen.getByLabelText(/^Query cache size \(/)).toHaveValue(15));
    });
  });

  describe('Restarting', () => {
    const withPendingHeap = () => {
      const configuration = sampleNodeConfiguration(nodeId);

      return {
        ...configuration,
        parameters: configuration.parameters.map((parameter) =>
          parameter.name === 'opensearch_heap' ? { ...parameter, pending_restart: true } : parameter,
        ),
      };
    };

    it('restarts this Data Node after saving a setting which requires a restart', async () => {
      const client = mockManagedConfigurationApi([sampleClusterConfiguration, sampleNodeConfiguration(nodeId)]);
      const notify = jest.spyOn(UserNotification, 'success');
      renderPage();

      await changeConfigurationField('OpenSearch JVM heap', '4', 'GB');
      expect(getApplyButton()).toHaveAccessibleName('Apply changes and restart Data Node');
      await userEvent.click(getApplyButton());

      await waitFor(() => expect(client.restartNode).toHaveBeenCalledWith(nodeId));
      expect(client.update).toHaveBeenCalledWith(expect.objectContaining({ values: { opensearch_heap: '4g' } }));
      expect(client.restartAll).not.toHaveBeenCalled();
      expect(notify).toHaveBeenCalledWith('Configuration saved. Restarting this Data Node.');
    });

    it('saves without restarting when only saving is requested', async () => {
      const client = mockManagedConfigurationApi([sampleClusterConfiguration, sampleNodeConfiguration(nodeId)]);
      renderPage();

      await changeConfigurationField('OpenSearch JVM heap', '4', 'GB');
      await userEvent.click(screen.getByRole('button', { name: 'Save changes' }));

      await waitFor(() => expect(client.update).toHaveBeenCalled());
      expect(client.restartNode).not.toHaveBeenCalled();
    });

    it('restarts a Data Node whose saved values are not in use yet without any changes', async () => {
      const client = mockManagedConfigurationApi([sampleClusterConfiguration, withPendingHeap()]);
      renderPage();

      const restartButton = await screen.findByRole('button', { name: 'Restart Data Node' });
      expect(restartButton).toBeEnabled();
      await userEvent.click(restartButton);

      await waitFor(() => expect(client.restartNode).toHaveBeenCalledWith(nodeId));
    });

    it('offers a restart when settings shared by all Data Nodes are not in use on this Data Node yet', async () => {
      const client = mockManagedConfigurationApi([
        sampleClusterConfiguration,
        { ...sampleNodeConfiguration(nodeId), restart_required: true, pending_nodes: [nodeId] },
      ]);
      renderPage();

      expect(
        await screen.findByText(/Settings shared by all Data Nodes have been saved, but this Data Node does not use/),
      ).toBeInTheDocument();
      expect(screen.getByRole('link', { name: 'Data Node Configuration' })).toHaveAttribute(
        'href',
        RoutePaths.SYSTEM.CLUSTER.DATANODE_CONFIGURATION,
      );
      await userEvent.click(screen.getByRole('button', { name: 'Restart Data Node' }));

      await waitFor(() => expect(client.restartNode).toHaveBeenCalledWith(nodeId));
    });

    it('locks the restart and shows progress while this Data Node restarts', async () => {
      const client = mockManagedConfigurationApi([
        sampleClusterConfiguration,
        { ...withPendingHeap(), restarting_nodes: [nodeId] },
      ]);
      renderPage();

      expect(await screen.findByRole('status')).toHaveTextContent('Restarting this Data Node.');
      expect(screen.queryByRole('button', { name: 'Restart Data Node' })).not.toBeInTheDocument();
      expect(getApplyButton()).toBeDisabled();

      // Changes can still be saved, they are picked up by the restart which is running already
      await changeConfigurationField('OpenSearch JVM heap', '4', 'GB');
      expect(getApplyButton()).toHaveAccessibleName('Apply changes');
      await userEvent.click(getApplyButton());

      await waitFor(() => expect(client.update).toHaveBeenCalled());
      expect(client.restartNode).not.toHaveBeenCalled();
    });

    it('locks the restart right after it has been requested', async () => {
      const client = mockManagedConfigurationApi([sampleClusterConfiguration, withPendingHeap()]);
      renderPage();

      await userEvent.click(await screen.findByRole('button', { name: 'Restart Data Node' }));

      await waitFor(() => expect(client.restartNode).toHaveBeenCalledTimes(1));
      expect(await screen.findByRole('status')).toHaveTextContent('Restarting this Data Node.');
      expect(screen.queryByRole('button', { name: 'Restart Data Node' })).not.toBeInTheDocument();
    });

    it('keeps the saved values and reports when the restart fails', async () => {
      const client = mockManagedConfigurationApi([sampleClusterConfiguration, sampleNodeConfiguration(nodeId)]);
      client.restartNode.mockRejectedValueOnce(new Error('Data Node is not reachable'));
      const notifyError = jest.spyOn(UserNotification, 'error');
      renderPage();

      await changeConfigurationField('OpenSearch JVM heap', '4', 'GB');
      await userEvent.click(getApplyButton());

      await waitFor(() =>
        expect(notifyError).toHaveBeenCalledWith(
          expect.stringContaining('Data Node is not reachable'),
          'Configuration saved, but this Data Node could not be restarted',
        ),
      );
      expect(await savedValueOf('opensearch_heap', nodeId)).toBe('4g');
    });
  });

  describe('Controls and validation', () => {
    it('saves node roles as a comma-separated string for this node', async () => {
      const update = jest.spyOn(managedConfigurationApi, 'update');
      renderPage();
      await screen.findByRole('combobox', { name: 'Node roles' });

      await selectEvent.chooseOption('Node roles', 'Search');
      screen.getByRole('link', { name: 'Node roles' }).focus();
      await userEvent.keyboard('{Enter}');
      expect(screen.getByRole('combobox', { name: 'Node roles' })).toHaveFocus();
      await save();

      expect(update).toHaveBeenCalledWith(
        { node_roles: 'cluster_manager,data,ingest,remote_cluster_client,search' },
        nodeId,
      );
    });

    it('trims spaced node roles before adding another role', async () => {
      mockManagedConfigurationApi([managedConfigurationResponse({ node_roles: 'data, search' }, nodeId)]);
      const update = jest.spyOn(managedConfigurationApi, 'update');
      renderPage();
      await screen.findByRole('combobox', { name: 'Node roles' });

      await selectEvent.chooseOption('Node roles', 'Ingest');
      await save();

      expect(update).toHaveBeenCalledWith({ node_roles: 'data,search,ingest' }, nodeId);
    });

    it('keeps keyboard focus on node roles when their error appears', async () => {
      renderPage();
      await changeConfigurationField('OpenSearch JVM heap', '0', 'GB');
      await userEvent.click(getApplyButton());
      await screen.findByText('Enter a value in a supported format.');

      await userEvent.click(screen.getByRole('combobox', { name: 'Node roles' }));
      await userEvent.keyboard('{Backspace}{Backspace}{Backspace}{Backspace}');

      await screen.findByText('Enter a value.');
      const roles = screen.getByRole('combobox', { name: 'Node roles' });
      expect(roles).toHaveFocus();
      expect(roles).toHaveAccessibleErrorMessage('Enter a value.');
    });

    it('saves the heap size while the node reports a role the editor does not offer', async () => {
      mockManagedConfigurationApi([
        managedConfigurationResponse({ opensearch_heap: '2g', node_roles: 'cluster_manager,data,warm' }, nodeId),
      ]);
      const update = jest.spyOn(managedConfigurationApi, 'update');
      renderPage();

      await changeConfigurationField('OpenSearch JVM heap', '4', 'GB');
      await save();

      expect(update).toHaveBeenCalledWith({ opensearch_heap: '4g' }, nodeId);
    });

    it('shows a heap size with surrounding whitespace in its unit', async () => {
      mockManagedConfigurationApi([managedConfigurationResponse({ opensearch_heap: ' 512m ' }, nodeId)]);
      renderPage();

      expect(await screen.findByRole('spinbutton', { name: 'OpenSearch JVM heap (MB)' })).toHaveValue(512);
    });

    it('opens the category containing the first invalid field and focuses it on save', async () => {
      const confirm = jest.spyOn(window, 'confirm').mockReturnValue(false);
      const update = jest.spyOn(managedConfigurationApi, 'update');
      const router = renderPage();
      await changeConfigurationField('OpenSearch JVM heap', '0', 'GB');
      await userEvent.click(screen.getByRole('link', { name: 'Search' }));
      await changeConfigurationField('Query cache size', '15', '% of heap');
      await userEvent.click(getApplyButton());
      const heap = await screen.findByRole('spinbutton', { name: 'OpenSearch JVM heap (GB)' });
      await waitFor(() => expect(heap).toHaveFocus());
      expect(heap).toHaveValue(0);
      expect(router.state.location.pathname).toBe(`${nodePath}/${nodeSettingsSection}`);
      expect(heap).toHaveAccessibleDescription(/Enter a value in a supported format\./);
      expect(update).not.toHaveBeenCalled();
      expect(confirm).not.toHaveBeenCalled();
      await changeConfigurationField('OpenSearch JVM heap', '4', 'GB');
      await save();
      expect(update).toHaveBeenCalledWith({ opensearch_heap: '4g', [cacheSizeName]: '15%' }, nodeId);
    });
  });

  describe('Permissions', () => {
    it('keeps details visible without exposing configuration to users lacking read permission', async () => {
      const get = jest.spyOn(managedConfigurationApi, 'get');
      asMock(useCurrentUser).mockReturnValue(defaultUser.toBuilder().permissions([]).build());
      renderPage('');

      await screen.findByRole('heading', { name: `Data Nodes: ${dataNodes[0].hostname}` });
      expect(get).not.toHaveBeenCalled();
    });
  });

  describe('Reset values', () => {
    it.each([
      { scenario: 'unknown', fallback: null, amount: null },
      { scenario: 'different', fallback: '1g', amount: 1 },
      { scenario: 'identical', fallback: '4g', amount: 4 },
    ])(
      'stages resets with $scenario fallbacks, supports cancel and sends null on apply',
      async ({ fallback, amount }) => {
        const configuration = managedConfigurationResponse({ opensearch_heap: '4g' }, nodeId);
        mockManagedConfigurationApi([
          {
            ...configuration,
            parameters: configuration.parameters.map((parameter) =>
              parameter.name === 'opensearch_heap'
                ? { ...parameter, node_value: fallback, node_source: 'config_file' }
                : parameter,
            ),
          },
        ]);
        const update = jest.spyOn(managedConfigurationApi, 'update');
        renderPage();

        const resetButton = await screen.findByRole('button', { name: 'Reset value for OpenSearch JVM heap' });
        const heap = screen.getByRole('spinbutton', { name: 'OpenSearch JVM heap (GB)' });
        await userEvent.click(resetButton);

        expect(heap).toHaveValue(amount);
        expect(heap).toHaveFocus();
        expect(heap).toHaveAccessibleDescription(
          fallback === null
            ? /^Description of OpenSearch JVM heap\. opensearch_heap Requires restart$/
            : /Current source: Configuration file/,
        );
        expect(resetButton).toBeDisabled();
        expect(getApplyButton()).toBeEnabled();
        expect(update).not.toHaveBeenCalled();

        await userEvent.click(screen.getByRole('button', { name: 'Cancel' }));

        expect(heap).toHaveValue(4);
        expect(heap).toHaveAccessibleDescription(/Current source: This field/);
        expect(resetButton).toBeEnabled();
        expect(getApplyButton()).toBeDisabled();

        await userEvent.click(resetButton);
        if (fallback !== null) {
          await userEvent.click(screen.getByRole('button', { name: 'OpenSearch JVM heap unit: GB' }));
          await userEvent.click(screen.getByRole('menuitem', { name: 'GB' }));
        }
        await save();

        expect(update).toHaveBeenCalledWith({ opensearch_heap: null }, nodeId);
        expect(heap).toHaveValue(amount);
        expect(screen.queryByRole('button', { name: 'Reset value for OpenSearch JVM heap' })).not.toBeInTheDocument();
      },
    );
  });

  describe('Drafts and navigation', () => {
    it('keeps edits across categories and saves all of them in one request', async () => {
      const confirm = jest.spyOn(window, 'confirm').mockReturnValue(false);
      const update = jest.spyOn(managedConfigurationApi, 'update');
      renderPage();
      await userEvent.click(await screen.findByRole('button', { name: 'Reset value for OpenSearch JVM heap' }));
      await changeConfigurationField('OpenSearch JVM heap', '4', 'GB');
      await userEvent.click(screen.getByRole('link', { name: 'Search' }));
      await changeConfigurationField('Query cache size', '15', '% of heap');
      await userEvent.click(screen.getByRole('link', { name: 'Node Settings' }));
      expect(await screen.findByRole('spinbutton', { name: 'OpenSearch JVM heap (GB)' })).toHaveValue(4);
      expect(screen.getAllByRole('form', { name: 'Data Node configuration' })).toHaveLength(1);
      expect(screen.getAllByRole('button', { name: /apply changes/i })).toHaveLength(1);
      expect(confirm).not.toHaveBeenCalled();
      await save();
      expect(update).toHaveBeenCalledTimes(1);
      expect(update).toHaveBeenCalledWith({ opensearch_heap: '4g', [cacheSizeName]: '15%' }, nodeId);
      await userEvent.click(screen.getByRole('link', { name: 'Search' }));
      expect(await screen.findByRole('spinbutton', { name: 'Query cache size (% of heap)' })).toHaveValue(15);
      expect(getApplyButton()).toBeDisabled();
      expect(confirm).not.toHaveBeenCalled();
    });

    it('keeps the unit chosen for an emptied field across categories', async () => {
      const update = jest.spyOn(managedConfigurationApi, 'update');
      renderPage();
      await userEvent.click(await screen.findByRole('button', { name: 'OpenSearch JVM heap unit: GB' }));
      await userEvent.click(await screen.findByRole('menuitem', { name: 'MB' }));
      await userEvent.clear(screen.getByRole('spinbutton', { name: 'OpenSearch JVM heap (MB)' }));
      await userEvent.click(screen.getByRole('link', { name: 'Search' }));
      await userEvent.click(await screen.findByRole('link', { name: 'Node Settings' }));

      await userEvent.type(await screen.findByRole('spinbutton', { name: 'OpenSearch JVM heap (MB)' }), '512');
      await save();

      expect(update).toHaveBeenCalledWith({ opensearch_heap: '512m' }, nodeId);
    });

    it('cancels edits in every category without saving or warning on subsequent navigation', async () => {
      const confirm = jest.spyOn(window, 'confirm').mockReturnValue(false);
      const update = jest.spyOn(managedConfigurationApi, 'update');
      renderPage();
      await changeConfigurationField('OpenSearch JVM heap', '4', 'GB');
      await userEvent.click(screen.getByRole('link', { name: 'Search' }));
      await changeConfigurationField('Query cache size', '15', '% of heap');
      await userEvent.click(screen.getByRole('button', { name: 'Cancel' }));
      expect(screen.getByRole('spinbutton', { name: 'Query cache size (% of heap)' })).toHaveValue(10);
      expect(screen.queryByRole('alert')).not.toBeInTheDocument();
      expect(getApplyButton()).toHaveAccessibleName('Apply changes');
      await userEvent.click(screen.getByRole('link', { name: 'Node Settings' }));
      expect(await screen.findByRole('spinbutton', { name: 'OpenSearch JVM heap (GB)' })).toHaveValue(2);
      expect(getApplyButton()).toBeDisabled();
      expect(update).not.toHaveBeenCalled();
      await userEvent.click(screen.getByRole('link', { name: 'Other Data Node' }));
      await screen.findByRole('spinbutton', { name: 'Query cache size (% of heap)' });
      expect(confirm).not.toHaveBeenCalled();
    });

    it('keeps the current node and its draft when switching nodes is declined', async () => {
      const confirm = jest.spyOn(window, 'confirm').mockReturnValue(false);
      const update = jest.spyOn(managedConfigurationApi, 'update');
      const router = renderPage();
      await changeConfigurationField('OpenSearch JVM heap', '4', 'GB');
      await userEvent.click(screen.getByRole('link', { name: 'Other Data Node' }));
      expect(confirm).toHaveBeenCalledTimes(1);
      expect(router.state.location.pathname).toBe(`${nodePath}/${nodeSettingsSection}`);
      expect(screen.getByRole('spinbutton', { name: 'OpenSearch JVM heap (GB)' })).toHaveValue(4);
      expect(update).not.toHaveBeenCalled();
    });

    it('discards the current draft when switching nodes is confirmed', async () => {
      const confirm = jest.spyOn(window, 'confirm').mockReturnValue(true);
      const update = jest.spyOn(managedConfigurationApi, 'update');
      const router = renderPage();
      await changeConfigurationField('OpenSearch JVM heap', '4', 'GB');
      await userEvent.click(screen.getByRole('link', { name: 'Other Data Node' }));
      expect(confirm).toHaveBeenCalledTimes(1);
      expect(await screen.findByRole('spinbutton', { name: 'Query cache size (% of heap)' })).toHaveValue(10);
      expect(router.state.location.pathname).toBe(`${otherNodePath}/search`);
      await userEvent.click(screen.getByRole('link', { name: 'First Data Node' }));
      await screen.findByRole('spinbutton', { name: 'Query cache size (% of heap)' });
      await userEvent.click(screen.getByRole('link', { name: 'Node Settings' }));
      expect(await screen.findByRole('spinbutton', { name: 'OpenSearch JVM heap (GB)' })).toHaveValue(2);
      expect(update).not.toHaveBeenCalled();
    });
  });
});
