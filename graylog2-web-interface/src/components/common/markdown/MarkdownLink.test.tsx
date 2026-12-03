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
import usePluginEntities from 'hooks/usePluginEntities';
import RightSidebarContext from 'contexts/RightSidebarContext';
import type { RightSidebarContextType } from 'contexts/RightSidebarContext';

import MarkdownLink from './MarkdownLink';

jest.mock('hooks/usePluginEntities');

const openSidebar = jest.fn();

const WithSidebar = ({ children }: React.PropsWithChildren) => (
  <RightSidebarContext.Provider value={{ openSidebar } as unknown as RightSidebarContextType}>
    {children}
  </RightSidebarContext.Provider>
);

describe('MarkdownLink', () => {
  const onClick = jest.fn();

  beforeEach(() => {
    jest.clearAllMocks();
    asMock(usePluginEntities).mockReturnValue([{ uriSegment: 'investigations', resolve: () => ({ onClick }) }]);
  });

  it('opens the sidebar without exposing the internal URI as an href', async () => {
    render(
      <WithSidebar>
        <MarkdownLink href="entity:investigations/5f4dcc3b5aa765d61d8327de">Investigation</MarkdownLink>
      </WithSidebar>,
    );

    const link = screen.getByRole('link', { name: 'Investigation' });

    expect(link).not.toHaveAttribute('href');

    await userEvent.click(link);

    expect(onClick).toHaveBeenCalledWith({ openSidebar });
  });

  it('opens the sidebar when the link is activated by keyboard', async () => {
    render(
      <WithSidebar>
        <MarkdownLink href="entity:investigations/5f4dcc3b5aa765d61d8327de">Investigation</MarkdownLink>
      </WithSidebar>,
    );

    screen.getByRole('link', { name: 'Investigation' }).focus();
    await userEvent.keyboard('{Enter}');

    expect(onClick).toHaveBeenCalledWith({ openSidebar });
  });

  it('shows the text of a sidebar link where there is no sidebar', () => {
    render(<MarkdownLink href="entity:investigations/5f4dcc3b5aa765d61d8327de">Investigation</MarkdownLink>);

    expect(screen.getByText('Investigation')).toBeInTheDocument();
    expect(screen.queryByRole('link')).not.toBeInTheDocument();
  });

  it('renders the title a resolver provides for a routed entity', () => {
    asMock(usePluginEntities).mockImplementation((key) =>
      key === 'markdown.entityLinkResolvers'
        ? [
            {
              uriSegment: 'streams',
              resolve: ([id]) => ({
                grnType: 'stream',
                id,
                Title: ({ id: streamId }) => <>Title of {streamId}</>,
              }),
            },
          ]
        : [],
    );

    render(<MarkdownLink href="entity:streams/5f4dcc3b5aa765d61d8327de">5f4dcc3b5aa765d61d8327de</MarkdownLink>);

    expect(screen.getByRole('link', { name: 'Title of 5f4dcc3b5aa765d61d8327de' })).toHaveAttribute(
      'href',
      expect.stringContaining('/streams/5f4dcc3b5aa765d61d8327de/search'),
    );
  });

  it('lets a resolver render the link itself', () => {
    asMock(usePluginEntities).mockImplementation((key) =>
      key === 'markdown.entityLinkResolvers'
        ? [
            {
              uriSegment: 'notebook-cells',
              resolve: ([id]) => ({
                id,
                Link: ({ id: cellId, children }) => (
                  <button type="button" title={`Go to ${cellId}`}>
                    {children}
                  </button>
                ),
              }),
            },
          ]
        : [],
    );

    render(<MarkdownLink href="entity:notebook-cells/cell-1">cell 3</MarkdownLink>);

    expect(screen.getByRole('button', { name: 'Go to cell-1' })).toHaveTextContent('cell 3');
    expect(screen.queryByRole('link')).not.toBeInTheDocument();
  });

  it('resolves legacy graylog:/// links', async () => {
    render(
      <WithSidebar>
        <MarkdownLink href="graylog:///investigations/5f4dcc3b5aa765d61d8327de">Investigation</MarkdownLink>
      </WithSidebar>,
    );

    await userEvent.click(screen.getByRole('link', { name: 'Investigation' }));

    expect(onClick).toHaveBeenCalledWith({ openSidebar });
  });

  it.each([
    ['of a segment no resolver claims', 'entity:outputs/5f4dcc3b5aa765d61d8327de'],
    ['a resolver declines', 'entity:investigations/5f4dcc3b'],
    ['of another Graylog', 'entity://cluster-2/investigations/5f4dcc3b5aa765d61d8327de'],
    ['in the legacy scheme of a segment no resolver claims', 'graylog:///outputs/5f4dcc3b5aa765d61d8327de'],
  ])('shows the text of an entity link %s', (_description, href) => {
    asMock(usePluginEntities).mockReturnValue([
      { uriSegment: 'investigations', resolve: ([id]) => (id.length === 24 ? { onClick } : null) },
    ]);

    render(<MarkdownLink href={href}>Syslog output</MarkdownLink>);

    expect(screen.getByText('Syslog output')).toBeInTheDocument();
    expect(screen.queryByRole('link')).not.toBeInTheDocument();
  });

  it('keeps the href for a link no resolver claims', () => {
    render(<MarkdownLink href="https://graylog.org">Docs</MarkdownLink>);

    expect(screen.getByRole('link', { name: /Docs/ })).toHaveAttribute('href', 'https://graylog.org');
  });

  it('renders a relative URL as internal link', () => {
    render(<MarkdownLink href="/streams?foo=bar#baz">Streams</MarkdownLink>);

    expect(screen.getByRole('link', { name: 'Streams' })).toHaveAttribute('href', '/streams?foo=bar#baz');
  });

  it('keeps links to other origins external', () => {
    render(<MarkdownLink href="https://example.org/streams">Other</MarkdownLink>);

    expect(screen.getByRole('link', { name: /Other/ })).toHaveAttribute('target', '_blank');
  });
});
