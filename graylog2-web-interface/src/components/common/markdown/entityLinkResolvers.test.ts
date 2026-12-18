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
import { usePluginExports } from 'views/test/testPlugins';
import type { QualifiedUrl } from 'routing/Routes';
import viewsBindings from 'views/bindings';

import entityLinkResolvers from './entityLinkResolvers';
import EventDefinitionLink from './EventDefinitionLink';

const ULID = '01J9Z3K5V6W7X8Y9Z0A1B2C3D4';

const resolve = (uriSegment: string, id: string) =>
  entityLinkResolvers.find((resolver) => resolver.uriSegment === uriSegment).resolve([id]);

describe('entityLinkResolvers', () => {
  it.each([
    ['streams', 'stream', '5cdab2293d27467fbe9e8a72'],
    ['dashboards', 'dashboard', '5cdab2293d27467fbe9e8a72'],
    ['searches', 'search', '5cdab2293d27467fbe9e8a72'],
    ['event-notifications', 'notification', '5cdab2293d27467fbe9e8a72'],
    ['index-sets', 'index_set', '5cdab2293d27467fbe9e8a72'],
    ['inputs', 'input', '5cdab2293d27467fbe9e8a72'],
    ['pipelines', 'pipeline', '5cdab2293d27467fbe9e8a72'],
    ['pipeline-rules', 'pipeline_rule', '5cdab2293d27467fbe9e8a72'],
  ])('links %s to the page of the %s', (uriSegment, grnType, id) => {
    expect(resolve(uriSegment, id)).toEqual(expect.objectContaining({ grnType, id }));
  });

  it('shows the title of linked streams', () => {
    expect(resolve('streams', '5cdab2293d27467fbe9e8a72')).toHaveProperty('Title');
  });

  it.each([
    ['inputs', '5cdab2293d27'],
    ['inputs', 'syslog-udp'],
    ['streams', '5cdab2293d27467fbe9e8a72a'],
    ['dashboards', 'graylog-security-views__overview'],
    ['dashboards', undefined],
    ['nodes', undefined],
    ['events', '5cdab2293d27467fbe9e8a72'],
    ['event-definitions', ULID],
  ])('does not link %s with the id %s', (uriSegment, id) => {
    expect(resolve(uriSegment, id)).toBeNull();
  });

  it('opens events in the sidebar', () => {
    const resolved = resolve('events', ULID);
    const openSidebar = jest.fn();

    if (!resolved || !('onClick' in resolved)) {
      throw new Error('events did not resolve to a sidebar link');
    }

    resolved.onClick({ openSidebar });

    expect(openSidebar).toHaveBeenCalledWith(
      expect.objectContaining({ props: { alertId: ULID, definitionId: undefined } }),
    );
    expect(viewsBindings['sidebar.components'].map(({ key }) => key)).toContain(
      openSidebar.mock.calls[0][0].componentKey,
    );
  });

  // Checks the user's permission before it opens the sidebar.
  it('renders event definition links with their own link', () => {
    expect(resolve('event-definitions', '5cdab2293d27467fbe9e8a72')).toEqual({
      id: '5cdab2293d27467fbe9e8a72',
      Link: EventDefinitionLink,
    });
  });

  it('links nodes with a link that checks the nodes of the cluster', () => {
    expect(resolve('nodes', 'graylog-node-1')).toEqual({ id: 'graylog-node-1', Link: expect.any(Function) });
  });

  describe('with a plugin that has pages for other ids', () => {
    usePluginExports({
      entityRoutes: [
        (id, type) =>
          type === 'dashboard' && id === 'graylog-security-views__overview'
            ? ('/security' as QualifiedUrl<string>)
            : null,
      ],
    });

    it('links the ids the plugin has a page for', () => {
      expect(resolve('dashboards', 'graylog-security-views__overview')).toEqual({
        grnType: 'dashboard',
        id: 'graylog-security-views__overview',
      });
    });

    it('does not link other ids', () => {
      expect(resolve('dashboards', 'graylog-security-views__unknown')).toBeNull();
      expect(resolve('inputs', 'graylog-security-views__overview')).toBeNull();
    });
  });
});
