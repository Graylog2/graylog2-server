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
import { useContext, useEffect } from 'react';
import { render, screen, waitFor } from 'wrappedTestingLibrary';
import mermaid from 'mermaid';

import asMock from 'helpers/mocking/AsMock';
import Widget from 'views/logic/widgets/Widget';
import useRenderCompletionCallback from 'views/components/widgets/useRenderCompletionCallback';
import RenderCompletionCallback from 'views/components/widgets/RenderCompletionCallback';
import useMarkdownConfig from 'components/common/useMarkdownConfig';

import EmptyWidgetState from './EmptyWidgetState';

jest.mock('views/components/widgets/useRenderCompletionCallback');
jest.mock('components/common/useMarkdownConfig', () => jest.fn());
jest.mock('mermaid', () => ({
  __esModule: true,
  default: { initialize: jest.fn(), render: jest.fn() },
}));

describe('EmptyWidgetState', () => {
  const widget = Widget.builder().id('w1').type('dummy').config({}).build();
  const content = <span>widget-content</span>;

  beforeEach(() => {
    asMock(useRenderCompletionCallback).mockReturnValue(() => {});
    asMock(useMarkdownConfig).mockReturnValue({ isInitialLoading: false, data: undefined } as ReturnType<
      typeof useMarkdownConfig
    >);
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
    render(
      <EmptyWidgetState widget={widget.withEmptyState('[Read the docs](https://example.org/docs)')}>
        {content}
      </EmptyWidgetState>,
    );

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

  describe('render completion', () => {
    const onRenderComplete = jest.fn();

    beforeEach(() => {
      onRenderComplete.mockClear();
      asMock(useRenderCompletionCallback).mockReturnValue(onRenderComplete);
    });

    it('reports completion once the text is rendered', async () => {
      render(<EmptyWidgetState widget={widget}>{content}</EmptyWidgetState>);

      await screen.findByText('No data found');

      expect(onRenderComplete).toHaveBeenCalledTimes(1);
    });

    it('waits for the markdown configuration to load', async () => {
      asMock(useMarkdownConfig).mockReturnValue({ isInitialLoading: true, data: undefined } as ReturnType<
        typeof useMarkdownConfig
      >);

      const { rerender } = render(<EmptyWidgetState widget={widget}>{content}</EmptyWidgetState>);

      await screen.findByText(/Loading/);

      expect(onRenderComplete).not.toHaveBeenCalled();

      asMock(useMarkdownConfig).mockReturnValue({ isInitialLoading: false, data: undefined } as ReturnType<
        typeof useMarkdownConfig
      >);

      rerender(<EmptyWidgetState widget={widget}>{content}</EmptyWidgetState>);

      await screen.findByText('No data found');
      await waitFor(() => expect(onRenderComplete).toHaveBeenCalledTimes(1));
    });

    it('waits for a diagram in the text', async () => {
      let finishDiagram: (result: { svg: string; diagramType: string }) => void;
      asMock(mermaid.render).mockReturnValue(
        new Promise((resolve) => {
          finishDiagram = resolve;
        }),
      );

      render(
        <EmptyWidgetState widget={widget.withEmptyState('```mermaid\ngraph TD\nA-->B\n```')}>
          {content}
        </EmptyWidgetState>,
      );

      await waitFor(() => expect(mermaid.render).toHaveBeenCalled());

      expect(onRenderComplete).not.toHaveBeenCalled();

      finishDiagram({ svg: '<svg><text>Start</text></svg>', diagramType: 'flowchart' });

      await waitFor(() => expect(onRenderComplete).toHaveBeenCalledTimes(1));
    });

    it('does not let the shown widget report completion before the text is ready', async () => {
      asMock(useMarkdownConfig).mockReturnValue({ isInitialLoading: true, data: undefined } as ReturnType<
        typeof useMarkdownConfig
      >);

      const Reporting = () => {
        const callback = useContext(RenderCompletionCallback);
        useEffect(() => callback(), [callback]);

        return <span>reporting-widget</span>;
      };

      render(
        <EmptyWidgetState widget={widget}>
          <Reporting />
        </EmptyWidgetState>,
      );

      await screen.findByText('reporting-widget');

      expect(onRenderComplete).not.toHaveBeenCalled();
    });

    it('does not wait for a shown widget that never reports completion', async () => {
      render(<EmptyWidgetState widget={widget}>{content}</EmptyWidgetState>);

      await waitFor(() => expect(onRenderComplete).toHaveBeenCalledTimes(1));
    });
  });
});
