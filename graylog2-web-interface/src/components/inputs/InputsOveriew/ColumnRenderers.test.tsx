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

import type { InputSummary } from 'hooks/usePaginatedInputs';

import customColumnRenderers from './ColumnRenderers';

const input: InputSummary = {
  id: 'input-1',
  title: 'My Test Input',
  type: 'org.graylog2.inputs.gelf.tcp.GELFTCPInput',
  name: 'GELF TCP',
  global: true,
  created_at: '2024-01-01T00:00:00Z',
  creator_user_id: 'admin',
  attributes: {},
  static_fields: {},
};

describe('Inputs overview ColumnRenderers', () => {
  it('renders the readable input type instead of the class name', () => {
    const { attributes } = customColumnRenderers({ nodes: undefined, isNodesError: false });

    render(<>{attributes.type.renderCell(input.type, input, undefined)}</>);

    expect(screen.getByText('GELF TCP')).toBeInTheDocument();
    expect(screen.queryByText(input.type)).not.toBeInTheDocument();
  });
});
