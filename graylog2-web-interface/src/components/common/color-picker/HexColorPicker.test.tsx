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

import HexColorPicker from './HexColorPicker';

describe('HexColorPicker', () => {
  it('shows the current color in the hex input', async () => {
    render(<HexColorPicker color="#ff0000" onChange={jest.fn()} />);

    expect(await screen.findByRole('textbox', { name: /hex color/i })).toHaveValue('#ff0000');
  });

  it('calls onChange with the normalized color once the input is a valid hex color', async () => {
    const onChange = jest.fn();
    render(<HexColorPicker color="#ff0000" onChange={onChange} />);

    const input = await screen.findByRole('textbox', { name: /hex color/i });
    await userEvent.clear(input);
    await userEvent.type(input, '#0F0');

    expect(onChange).toHaveBeenCalledTimes(1);
    expect(onChange).toHaveBeenCalledWith('#00ff00');
  });

  it('accepts a hex color without a leading #', async () => {
    const onChange = jest.fn();
    render(<HexColorPicker color="#ff0000" onChange={onChange} />);

    const input = await screen.findByRole('textbox', { name: /hex color/i });
    await userEvent.clear(input);
    await userEvent.paste('ffa245');

    expect(onChange).toHaveBeenCalledTimes(1);
    expect(onChange).toHaveBeenCalledWith('#ffa245');
  });

  it('does not call onChange for invalid input', async () => {
    const onChange = jest.fn();
    render(<HexColorPicker color="#ff0000" onChange={onChange} />);

    const input = await screen.findByRole('textbox', { name: /hex color/i });
    await userEvent.clear(input);
    await userEvent.type(input, 'not a color');

    expect(onChange).not.toHaveBeenCalled();
  });
});
