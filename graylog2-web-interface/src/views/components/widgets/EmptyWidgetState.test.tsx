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

import asMock from 'helpers/mocking/AsMock';
import Widget from 'views/logic/widgets/Widget';
import useRenderCompletionCallback from 'views/components/widgets/useRenderCompletionCallback';

import EmptyWidgetState from './EmptyWidgetState';

jest.mock('views/components/widgets/useRenderCompletionCallback');
jest.mock('mermaid', () => ({
  __esModule: true,
  default: { initialize: jest.fn(), render: jest.fn() },
}));

describe('EmptyWidgetState', () => {
  const widget = Widget.builder().id('w1').type('dummy').config({}).build();
  const content = <span>widget-content</span>;

  beforeEach(() => {
    asMock(useRenderCompletionCallback).mockReturnValue(() => {});
  });

  it('renders the default text when the widget has no empty state', async () => {
    render(<EmptyWidgetState widget={widget}>{content}</EmptyWidgetState>);

    expect(await screen.findByText('No data found')).toBeInTheDocument();
    expect(screen.getByText('This widget returned no results for the query and selected time range.')).toBeVisible();
  });

  it('renders the custom text instead of the default', async () => {
    render(<EmptyWidgetState widget={widget.withEmptyState('Nothing to see **here**')}>{content}</EmptyWidgetState>);

    expect(await screen.findByText('here')).toBeInTheDocument();
    expect(screen.queryByText('No data found')).not.toBeInTheDocument();
  });

  it('renders markdown links as links', async () => {
    render(<EmptyWidgetState widget={widget.withEmptyState('[Read the docs](https://example.org/docs)')}>
        {content}
      </EmptyWidgetState>);

    const link = await screen.findByRole('link', { name: /read the docs/i });

    expect(link).toHaveAttribute('href', 'https://example.org/docs');
  });

  it('does not render scripts or event handlers from the text', async () => {
    const { container } = render(
      <EmptyWidgetState
        widget={widget.withEmptyState('Hello <script>alert(1)</script> <img src=x onerror="alert(1)"> world')}>
        {content}
      </EmptyWidgetState>,
    );

    await screen.findByText(/Hello/);

    /* eslint-disable testing-library/no-container, testing-library/no-node-access -- asserting on elements that must not exist */
    expect(container.querySelector('script')).toBeNull();
    expect(container.querySelector('img')).toBeNull();
    expect(container.querySelector('[onerror]')).toBeNull();
    /* eslint-enable testing-library/no-container, testing-library/no-node-access */
  });

  it('shows the widget below the text', async () => {
    render(<EmptyWidgetState widget={widget}>{content}</EmptyWidgetState>);

    await screen.findByText('No data found');

    expect(screen.getByText('widget-content')).toBeInTheDocument();
  });

  it('reports that it rendered, so exports do not wait for it', async () => {
    const onRenderComplete = jest.fn();

    asMock(useRenderCompletionCallback).mockReturnValue(onRenderComplete);

    render(<EmptyWidgetState widget={widget}>{content}</EmptyWidgetState>);

    await screen.findByText('No data found');

    expect(onRenderComplete).toHaveBeenCalled();
  });
});
