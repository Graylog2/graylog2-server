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
import { render, screen, waitFor } from 'wrappedTestingLibrary';
import userEvent from '@testing-library/user-event';

import selectEvent from 'helpers/selectEvent';
import { Modal } from 'components/bootstrap';

import Select from './index';
import type { SelectProps } from './Select';

const createOption = (x) => ({ label: x, value: x });

type TestOption = { label?: string; value?: string; [key: string]: unknown };

describe('Select', () => {
  const defaultOptions = [
    { label: 'label1', value: 'value1' },
    { label: 'label2', value: 'value2' },
  ];
  const SimpleSelect = ({
    options = defaultOptions,
    onChange = () => {},
    ...rest
  }: Partial<SelectProps<unknown, TestOption>>) => (
    <Select className="simple-select" placeholder="Select value" options={options} onChange={onChange} {...rest} />
  );

  it('calls `onChange` upon selecting option', async () => {
    const options = ['foo', 'bar'].map(createOption);

    const onChange = jest.fn();

    render(<SimpleSelect options={options} onChange={onChange} />);

    await selectEvent.chooseOption('Select value', 'foo');

    await waitFor(() => expect(onChange).toHaveBeenCalledWith('foo', expect.any(Object)));
  });

  it('works with non-string options', async () => {
    const options = [23, 42].map(createOption);

    const onChange = jest.fn();

    render(<SimpleSelect options={options} onChange={onChange} />);

    await selectEvent.chooseOption('Select value', '42');

    await waitFor(() => expect(onChange).toHaveBeenCalledWith(42, expect.any(Object)));
  });

  it('closes only its menu, not the surrounding modal, on Escape', async () => {
    const onHide = jest.fn();

    render(
      <Modal show onHide={onHide}>
        <SimpleSelect />
      </Modal>,
    );

    selectEvent.openMenu(await selectEvent.findSelectInput('Select value'));
    await screen.findByRole('option', { name: 'label1' });

    await userEvent.keyboard('{Escape}');

    await waitFor(() => expect(screen.queryByRole('option', { name: 'label1' })).not.toBeInTheDocument());
    expect(onHide).not.toHaveBeenCalled();

    await userEvent.keyboard('{Escape}');

    expect(onHide).toHaveBeenCalled();
  });

  describe('Upgrade to react-select v2', () => {
    it('should support multiple values', async () => {
      const onChange = jest.fn();
      render(<SimpleSelect onChange={onChange} multi />);

      await selectEvent.chooseOption('Select value', ['label1', 'label2']);

      await waitFor(() => expect(onChange).toHaveBeenCalledWith('value1,value2', expect.any(Object)));
    });

    it('should disable select', async () => {
      render(<SimpleSelect disabled />);

      expect(await screen.findByLabelText('Select value')).toBeDisabled();
    });

    it('should clear to isClearable', async () => {
      const onChange = jest.fn();
      const { container } = render(<SimpleSelect onChange={onChange} clearable />);

      await selectEvent.chooseOption('Select value', 'label1');

      await waitFor(() => expect(onChange).toHaveBeenCalledWith('value1', expect.any(Object)));

      await selectEvent.clearAll(container, 'simple-select');

      await waitFor(() => expect(onChange).toHaveBeenCalledWith('', expect.any(Object)));
    });

    it('should use displayKey to select the option label', async () => {
      const onChange = jest.fn();
      const customOptions = [{ customLabel: 'my great label', value: 'value1' }];
      render(<SimpleSelect options={customOptions} onChange={onChange} displayKey="customLabel" menuIsOpen />);

      const select = await screen.findByLabelText('Select value');
      selectEvent.openMenu(select);

      await screen.findByRole('option', { name: 'my great label' });
    });

    it('should use valueKey to select the option value', async () => {
      const onChange = jest.fn();
      const customOptions = [{ label: 'label1', customValue: 42 }];
      render(<SimpleSelect options={customOptions} onChange={onChange} valueKey="customValue" menuIsOpen />);

      await selectEvent.chooseOption('Select value', 'label1');

      await waitFor(() => expect(onChange).toHaveBeenCalledWith(42, expect.any(Object)));
    });

    it("should use optionRenderer to customize options' appearance", async () => {
      const optionRenderer = (option: TestOption) => <span>Custom {option.label}</span>;
      render(<SimpleSelect optionRenderer={optionRenderer} menuIsOpen />);
      const select = await selectEvent.findSelectInput('Select value');

      selectEvent.openMenu(select);
      await screen.findByRole('option', { name: /Custom label1/i });
    });

    it("should use valueRenderer to customize selected value's appearance", async () => {
      const valueRenderer = (option: TestOption) => <span>Custom {option.value}</span>;
      render(<SimpleSelect valueRenderer={valueRenderer} value={defaultOptions[0].value} />);
      await screen.findByText('Custom value1');
    });

    it('should disable options that include a disabled property', async () => {
      const customOptions = [
        { label: 'enabled', value: 'enabled' },
        { label: 'disabled', value: 'disabled', disabled: true },
      ];
      render(<SimpleSelect options={customOptions} />);
      const select = await selectEvent.findSelectInput('Select value');
      selectEvent.openMenu(select);

      expect(await screen.findByRole('option', { name: 'enabled' })).toHaveAttribute('aria-disabled', 'false');
      expect(await screen.findByRole('option', { name: 'disabled' })).toHaveAttribute('aria-disabled', 'true');
    });

    it('should add custom props to input using inputProps', async () => {
      const inputProps = { id: 'myId' };
      render(<SimpleSelect inputProps={inputProps} />);

      const select = await selectEvent.findSelectInput('Select value');

      expect(select).toHaveAttribute('id', 'myId');
    });
  });
});
