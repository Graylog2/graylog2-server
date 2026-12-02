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
import { addWidget } from 'views/logic/slices/widgetActions';
import { createSearch } from 'fixtures/searches';
import mockDispatch from 'views/test/mockDispatch';
import type { RootState } from 'views/types';
import View from 'views/logic/views/View';
import { DEFAULT_TIMERANGE } from 'views/Constants';
import AddMessageCountActionHandler from 'views/logic/fieldactions/AddMessageCountActionHandler';
import AddMessageTableActionHandler from 'views/logic/fieldactions/AddMessageTableActionHandler';
import AddCustomAggregation from 'views/logic/creatoractions/AddCustomAggregation';
import AddEventsWidgetActionHandler from 'views/logic/widgets/events/AddEventsWidgetActionHandler';

jest.mock('views/logic/slices/widgetActions', () => ({
  addWidget: jest.fn(),
}));

describe('defaultWidgetTimerange in widget creators', () => {
  const dispatchForViewType = (type: View['type']) => {
    const view = createSearch().toBuilder().type(type).build();

    return mockDispatch({ view: { view, activeQuery: 'query-id-1' } } as RootState);
  };

  afterEach(() => {
    jest.clearAllMocks();
  });

  describe.each`
    widget                  | actionHandler
    ${'Message Count'}      | ${AddMessageCountActionHandler}
    ${'Message Table'}      | ${AddMessageTableActionHandler}
    ${'Custom Aggregation'} | ${AddCustomAggregation}
    ${'Events Overview'}    | ${AddEventsWidgetActionHandler}
  `('$widget', ({ actionHandler }) => {
    it('creates widget with default time range on a dashboard', async () => {
      await dispatchForViewType(View.Type.Dashboard)(actionHandler());

      expect(addWidget).toHaveBeenCalledWith(expect.objectContaining({ timerange: DEFAULT_TIMERANGE }));
    });

    it('creates widget without time range on a search', async () => {
      await dispatchForViewType(View.Type.Search)(actionHandler());

      expect(addWidget).toHaveBeenCalledWith(expect.objectContaining({ timerange: undefined }));
    });
  });
});
