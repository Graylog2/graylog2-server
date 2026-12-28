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
import { render, screen, waitFor } from 'wrappedTestingLibrary';
import userEvent from '@testing-library/user-event';

import ColorPickerPopover from './ColorPickerPopover';

const colors = [['#b71c1c', '#ce5246']];

const renderPopover = (onChange: React.ComponentProps<typeof ColorPickerPopover>['onChange'] = jest.fn()) =>
  render(
    <ColorPickerPopover
      id="color"
      color="#b71c1c"
      colors={colors}
      triggerNode={<button type="button">Change color</button>}
      onChange={onChange}
    />,
  );

const openPopover = async () => {
  await userEvent.click(screen.getByRole('button', { name: 'Change color' }));
  await screen.findByRole('heading', { name: 'Pick a color' });
};

const expectPopoverToBeClosed = () =>
  waitFor(() => expect(screen.queryByRole('heading', { name: 'Pick a color' })).not.toBeInTheDocument());

describe('ColorPickerPopover', () => {
  it('passes the picked color and closes when the consumer hides the popover', async () => {
    const onChange = jest.fn((_color: string, _event: unknown, hidePopover: () => void) => hidePopover());
    renderPopover(onChange);

    await openPopover();
    await userEvent.click(screen.getByTitle('#ce5246'));

    expect(onChange).toHaveBeenCalledWith('#ce5246', expect.anything(), expect.any(Function));
    await expectPopoverToBeClosed();
  });

  it('closes when clicking the trigger again', async () => {
    renderPopover();

    await openPopover();
    await userEvent.click(screen.getByRole('button', { name: 'Change color' }));

    await expectPopoverToBeClosed();
  });

  it('closes on a click outside of it', async () => {
    renderPopover();

    await openPopover();
    await userEvent.click(document.body);

    await expectPopoverToBeClosed();
  });
});
