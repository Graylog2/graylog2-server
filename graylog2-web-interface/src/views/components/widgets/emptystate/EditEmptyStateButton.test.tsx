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
import useFeature from 'hooks/useFeature';
import usePermissions from 'hooks/usePermissions';
import Widget from 'views/logic/widgets/Widget';
import { usePluginExports } from 'views/test/testPlugins';
import { emptyAggregationResult, isEmptyAggregationResult } from 'views/logic/widgets/isEmptyResult';

import EditEmptyStateButton from './EditEmptyStateButton';

jest.mock('hooks/useFeature');
jest.mock('hooks/usePermissions');
jest.mock('views/hooks/useActiveQueryId', () => ({ __esModule: true, default: () => 'query-id' }));
jest.mock('views/hooks/useQueryFieldTypes', () => ({ __esModule: true, default: () => [] }));
jest.mock('views/components/widgets/WidgetVisualizationContent', () => ({
  __esModule: true,
  default: () => <span>visualization-component</span>,
}));

jest.mock('components/common/MarkdownEditor/BaseEditor', () => ({
  __esModule: true,
  default: ({ value }: { value: string }) => <textarea aria-label="Empty state markdown" value={value} readOnly />,
}));

describe('EditEmptyStateButton', () => {
  usePluginExports({
    enterpriseWidgets: [
      {
        type: 'aggregation',
        displayName: 'Aggregation',
        visualizationComponent: () => null,
        editComponent: () => null,
        needsControlledHeight: () => true,
        searchTypes: () => [],
        isEmptyResult: isEmptyAggregationResult,
        emptyResult: emptyAggregationResult,
      },
      {
        type: 'text',
        displayName: 'Text',
        visualizationComponent: () => null,
        editComponent: () => null,
        needsControlledHeight: () => true,
        searchTypes: () => [],
      },
    ],
  });

  const aggregationWidget = Widget.builder().id('w1').type('aggregation').config({}).build().withEmptyState('Hello');
  const textWidget = Widget.builder().id('w2').type('text').config({}).build();

  const setup = ({ feature = true, isAdmin = true } = {}) => {
    asMock(useFeature).mockImplementation((name) => feature && name === 'widget_empty_state_editor');
    asMock(usePermissions).mockReturnValue({ isPermitted: () => true, isAnyPermitted: () => true, isAdmin });
  };

  const renderSUT = (widget: Widget = aggregationWidget) =>
    render(<EditEmptyStateButton widget={widget} onSave={async () => {}} />);

  it('opens the modal with the current text for administrators', async () => {
    setup();
    renderSUT();

    await userEvent.click(await screen.findByRole('button', { name: 'Edit empty state' }));

    expect(await screen.findByLabelText('Empty state markdown')).toHaveValue('Hello');
  });

  it('is not available for users who are not administrators', () => {
    setup({ isAdmin: false });
    renderSUT();

    expect(screen.queryByRole('button', { name: 'Edit empty state' })).not.toBeInTheDocument();
  });

  it('is not available when the feature is disabled', () => {
    setup({ feature: false });
    renderSUT();

    expect(screen.queryByRole('button', { name: 'Edit empty state' })).not.toBeInTheDocument();
  });

  it('is not available for widget types which cannot detect an empty result', () => {
    setup();
    renderSUT(textWidget);

    expect(screen.queryByRole('button', { name: 'Edit empty state' })).not.toBeInTheDocument();
  });
});
