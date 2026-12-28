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

import ColorPicker from './ColorPicker';

describe('ColorPicker', () => {
  it('renders the default swatches and returns the clicked color', async () => {
    const onChange = jest.fn();
    render(<ColorPicker onChange={onChange} />);

    await userEvent.click(await screen.findByTitle('#f06292'));

    expect(onChange).toHaveBeenCalledWith('#f06292', expect.anything());
  });

  it('renders custom swatches and returns colors in lower case', async () => {
    const onChange = jest.fn();
    render(<ColorPicker colors={[['#AABBCC', '#112233']]} onChange={onChange} />);

    expect(screen.queryByTitle('#f06292')).not.toBeInTheDocument();

    await userEvent.click(await screen.findByTitle('#aabbcc'));

    expect(onChange).toHaveBeenCalledWith('#aabbcc', expect.anything());
  });

  it('marks the selected color', async () => {
    render(<ColorPicker color="#F06292" onChange={jest.fn()} />);

    expect(await screen.findByTitle('#f06292')).toHaveAttribute('aria-pressed', 'true');
    expect(screen.getByTitle('#b71c1c')).toHaveAttribute('aria-pressed', 'false');
  });
});
