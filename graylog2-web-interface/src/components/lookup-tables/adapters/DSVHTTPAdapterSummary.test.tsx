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
import { render } from 'wrappedTestingLibrary';

import DSVHTTPAdapterSummary from './DSVHTTPAdapterSummary';

describe('DSVHTTPAdapterSummary', () => {
  it('shows the configured refresh interval', () => {
    const config = {
      url: 'https://example.test/data.csv',
      separator: ',',
      line_separator: '\n',
      quotechar: '"',
      ignorechar: '#',
      key_column: 'key',
      value_column: 'value',
      refresh_interval: 60,
      case_insensitive_lookup: false,
    };

    const { getByText } = render(<DSVHTTPAdapterSummary dataAdapter={{ config }} />);

    expect(getByText('60 seconds')).toBeInTheDocument();
  });
});
