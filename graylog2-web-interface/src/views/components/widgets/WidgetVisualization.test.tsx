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
import * as Immutable from 'immutable';
import { render, screen } from 'wrappedTestingLibrary';

import asMock from 'helpers/mocking/AsMock';
import Widget from 'views/logic/widgets/Widget';
import AggregationWidgetConfig from 'views/logic/aggregationbuilder/AggregationWidgetConfig';
import Series from 'views/logic/aggregationbuilder/Series';
import SearchError from 'views/logic/SearchError';
import useWidgetResults from 'views/components/useWidgetResults';
import { usePluginExports } from 'views/test/testPlugins';
import EmptyStatePreviewContext from 'views/components/contexts/EmptyStatePreviewContext';
import { isEmptyAggregationResult } from 'views/logic/widgets/isEmptyResult';

import WidgetVisualization from './WidgetVisualization';

jest.mock('views/components/useWidgetResults');
jest.mock('mermaid', () => ({
  __esModule: true,
  default: { initialize: jest.fn(), render: jest.fn() },
}));

const VisualizationStub = () => <span>visualization-component</span>;

describe('WidgetVisualization', () => {
  usePluginExports({
    enterpriseWidgets: [
      {
        type: 'aggregation',
        displayName: 'Aggregation',
        visualizationComponent: VisualizationStub,
        editComponent: () => <span>edit</span>,
        needsControlledHeight: () => true,
        searchTypes: () => [],
        isEmptyResult: isEmptyAggregationResult,
      },
      {
        type: 'text',
        displayName: 'Text',
        visualizationComponent: VisualizationStub,
        editComponent: () => <span>edit</span>,
        needsControlledHeight: () => true,
        searchTypes: () => [],
      },
    ],
  });

  const aggregationWidget = (visualization = 'bar') =>
    Widget.builder()
      .id('widget-id')
      .type('aggregation')
      .config(
        AggregationWidgetConfig.builder()
          .series([Series.forFunction('count()')])
          .visualization(visualization)
          .build(),
      )
      .build();
  const textWidget = Widget.builder().id('widget-id').type('text').config({}).build();

  const emptyData = { chart: { total: 0, rows: [] } };
  const dataWithRows = {
    chart: {
      total: 12,
      rows: [{ key: [], values: [{ key: ['count()'], value: 0, rollup: true, source: 'row-leaf' }] }],
    },
  };

  const renderSUT = (widget: Widget, editing: boolean = false) =>
    render(
      <WidgetVisualization
        id="widget-id"
        widget={widget}
        title="A title"
        editing={editing}
        queryId="query-id"
        fields={Immutable.List()}
        setLoadingState={() => {}}
        onToggleEdit={() => {}}
        onWidgetConfigChange={async () => {}}
      />,
    );

  const mockResults = (widgetData: unknown, error: Array<SearchError> | undefined = undefined) =>
    asMock(useWidgetResults).mockReturnValue({ widgetData, error });

  it('renders the empty state instead of the visualization when the aggregation has no results', async () => {
    mockResults(emptyData);

    renderSUT(aggregationWidget());

    expect(await screen.findByText('No data found')).toBeInTheDocument();
    expect(screen.queryByText('visualization-component')).not.toBeInTheDocument();
  });

  it('renders the visualization when the aggregation has rows', async () => {
    mockResults(dataWithRows);

    renderSUT(aggregationWidget());

    expect(await screen.findByText('visualization-component')).toBeInTheDocument();
    expect(screen.queryByText('No data found')).not.toBeInTheDocument();
  });

  it('renders the custom empty state text', async () => {
    mockResults(emptyData);

    renderSUT(aggregationWidget().toBuilder().emptyState('Custom *text*').build());

    expect(await screen.findByText('text')).toBeInTheDocument();
    expect(screen.queryByText('No data found')).not.toBeInTheDocument();
  });

  it('renders the error widget rather than the empty state when there are errors', async () => {
    mockResults(emptyData, [
      new SearchError({
        description: 'The widget has failed',
        query_id: 'query-id',
        search_type_id: 'search-type-id',
        type: 'query',
        backtrace: '',
      }),
    ]);

    renderSUT(aggregationWidget());

    expect(await screen.findByText('The widget has failed')).toBeInTheDocument();
    expect(screen.queryByText('No data found')).not.toBeInTheDocument();
  });

  it('renders the loading widget while there is no data', async () => {
    mockResults(undefined);

    renderSUT(aggregationWidget());

    expect(await screen.findByRole('status', { name: 'Loading widget content' })).toBeInTheDocument();
    expect(screen.queryByText('No data found')).not.toBeInTheDocument();
  });

  it('never renders the empty state for widget types without an emptiness check', async () => {
    mockResults(emptyData);

    renderSUT(textWidget);

    expect(await screen.findByText('visualization-component')).toBeInTheDocument();
    expect(screen.queryByText('No data found')).not.toBeInTheDocument();
  });

  it('renders the empty state while editing', async () => {
    mockResults(emptyData);

    renderSUT(aggregationWidget(), true);

    expect(await screen.findByText('No data found')).toBeInTheDocument();
  });

  it('renders the visualization instead of the empty state when the aggregation is not configured yet', async () => {
    mockResults(emptyData);

    renderSUT(
      Widget.builder().id('widget-id').type('aggregation').config(AggregationWidgetConfig.builder().build()).build(),
    );

    expect(await screen.findByText('visualization-component')).toBeInTheDocument();
    expect(screen.queryByText('No data found')).not.toBeInTheDocument();
  });

  describe('empty state preview', () => {
    const renderWithPreview = (widget: Widget, previewText: string | undefined) =>
      render(
        <EmptyStatePreviewContext.Provider value={{ text: previewText, setText: () => {} }}>
          <WidgetVisualization
            id="widget-id"
            widget={widget}
            title="A title"
            editing
            queryId="query-id"
            fields={Immutable.List()}
            setLoadingState={() => {}}
            onToggleEdit={() => {}}
            onWidgetConfigChange={async () => {}}
          />
        </EmptyStatePreviewContext.Provider>,
      );

    it('renders the text on top of the visualization while the empty state is edited', async () => {
      mockResults(dataWithRows);

      renderWithPreview(aggregationWidget(), 'Custom *text*');

      expect(await screen.findByText('visualization-component')).toBeInTheDocument();
      expect(screen.getByText('text')).toBeInTheDocument();
    });

    it('does not render a text on top of the visualization when nothing is edited', async () => {
      mockResults(dataWithRows);

      renderWithPreview(aggregationWidget().toBuilder().emptyState('Custom *text*').build(), undefined);

      expect(await screen.findByText('visualization-component')).toBeInTheDocument();
      expect(screen.queryByText('text')).not.toBeInTheDocument();
    });

    it('does not preview the default message when the draft is blank', async () => {
      mockResults(dataWithRows);

      renderWithPreview(aggregationWidget(), '  ');

      expect(await screen.findByText('visualization-component')).toBeInTheDocument();
      expect(screen.queryByText('No data found')).not.toBeInTheDocument();
    });

    it('renders the text only once when the widget has no results', async () => {
      mockResults(emptyData);

      renderWithPreview(aggregationWidget(), 'Custom *text*');

      expect(await screen.findAllByText('text')).toHaveLength(1);
    });

    it('previews the draft instead of the saved text when the widget has no results', async () => {
      mockResults(emptyData);

      renderWithPreview(aggregationWidget().toBuilder().emptyState('Saved').build(), 'Draft');

      expect(await screen.findByText('Draft')).toBeInTheDocument();
      expect(screen.queryByText('Saved')).not.toBeInTheDocument();
    });

    it('shows the default message when the draft is blank and the widget has no results', async () => {
      mockResults(emptyData);

      renderWithPreview(aggregationWidget().toBuilder().emptyState('Saved').build(), '');

      expect(await screen.findByText('No data found')).toBeInTheDocument();
    });
  });

  describe('number visualization', () => {
    it('renders the empty state when there are no results', async () => {
      mockResults(emptyData);

      renderSUT(aggregationWidget('numeric'));

      expect(await screen.findByText('No data found')).toBeInTheDocument();
      expect(screen.queryByText('visualization-component')).not.toBeInTheDocument();
    });

    it('still renders a value of 0 when there are results', async () => {
      mockResults(dataWithRows);

      renderSUT(aggregationWidget('numeric'));

      expect(await screen.findByText('visualization-component')).toBeInTheDocument();
      expect(screen.queryByText('No data found')).not.toBeInTheDocument();
    });
  });
});
