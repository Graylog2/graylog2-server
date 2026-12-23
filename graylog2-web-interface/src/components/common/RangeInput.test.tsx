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

import RangeInput from './RangeInput';

describe('<RangeInput />', () => {
  const SUT = (props: Partial<React.ComponentProps<typeof RangeInput>>) => (
    <RangeInput label="Range" id="range" value={[1, 4]} min={1} step={1} max={100} {...props} />
  );

  it('should render label and values', () => {
    render(<SUT />);

    expect(screen.getByText(/range/i)).toBeInTheDocument();

    const [thumb1, thumb2] = screen.getAllByRole('slider');

    expect(thumb1).toHaveAttribute('aria-valuenow', '1');
    expect(thumb2).toHaveAttribute('aria-valuenow', '4');
  });

  it('should update range with keyboard', async () => {
    const onChange = jest.fn();
    const onAfterChange = jest.fn();

    render(<SUT onChange={onChange} onAfterChange={onAfterChange} />);

    await userEvent.tab();
    await userEvent.tab();
    await userEvent.keyboard('{ArrowRight}');

    const [, thumb2] = screen.getAllByRole('slider');

    expect(thumb2).toHaveAttribute('aria-valuenow', '5');
    expect(onChange).toHaveBeenCalledWith([1, 5]);
    expect(onAfterChange).toHaveBeenCalledWith([1, 5]);
  });

  it('should allow both thumbs on the same value', async () => {
    const onAfterChange = jest.fn();

    render(<SUT value={[3, 4]} onAfterChange={onAfterChange} />);

    await userEvent.tab();
    await userEvent.keyboard('{ArrowRight}');

    expect(onAfterChange).toHaveBeenCalledWith([4, 4]);
  });

  it('should render a single slider for a single value', async () => {
    const onAfterChange = jest.fn();

    render(<SUT value={4} onAfterChange={onAfterChange} />);

    const thumb = screen.getByRole('slider');
    await userEvent.tab();
    await userEvent.keyboard('{ArrowRight}');

    expect(thumb).toHaveAttribute('aria-valuenow', '5');
    expect(onAfterChange).toHaveBeenCalledWith(5);
  });

  it('should show value passed by parent after change', () => {
    const { rerender } = render(<SUT />);

    rerender(<SUT value={[2, 8]} />);

    const [thumb1, thumb2] = screen.getAllByRole('slider');

    expect(thumb1).toHaveAttribute('aria-valuenow', '2');
    expect(thumb2).toHaveAttribute('aria-valuenow', '8');
  });
});
