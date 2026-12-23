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
import userEvent from '@testing-library/user-event';
import { render, screen, waitFor } from 'wrappedTestingLibrary';

import BootstrapModalForm from './BootstrapModalForm';

describe('BootstrapModalForm', () => {
  const children = <span>42</span>;

  const renderModalForm = (
    show: boolean = false,
    onSubmitForm: () => void = () => {},
    onCancel: () => void = () => {},
  ) => (
    <BootstrapModalForm title="Sample Form" show={show} onSubmitForm={onSubmitForm} onCancel={onCancel}>
      {children}
    </BootstrapModalForm>
  );

  it('does not show modal form when show property is false', async () => {
    render(renderModalForm(false));

    expect(screen.queryByRole('heading', { name: /Sample Form/i })).not.toBeInTheDocument();
    expect(screen.queryByText('42')).not.toBeInTheDocument();
  });

  it('shows modal form when show property is true', async () => {
    render(renderModalForm(true));

    await screen.findByRole('heading', { name: /Sample Form/i });
    await screen.findByText('42');
  });

  it('ignores backdrop clicks but still cancels on Escape', async () => {
    const onCancel = jest.fn();

    render(renderModalForm(true, undefined, onCancel));
    await screen.findByRole('dialog');

    // eslint-disable-next-line testing-library/no-node-access -- the backdrop has no role or text to query
    const overlay = document.querySelector('.mantine-Modal-overlay');

    expect(overlay).not.toBeNull();
    await userEvent.click(overlay);
    expect(onCancel).not.toHaveBeenCalled();

    await userEvent.keyboard('{Escape}');
    await waitFor(() => expect(onCancel).toHaveBeenCalledTimes(1));
  });

  it('calls onSubmit when form is submitted', async () => {
    const onCancel = jest.fn();
    const onSubmit = jest.fn();

    render(renderModalForm(true, onSubmit, onCancel));

    (await screen.findByRole('button', { name: 'Submit' })).click();

    await waitFor(() => {
      expect(onSubmit).toHaveBeenCalled();
    });

    expect(onCancel).not.toHaveBeenCalled();
  });

  describe('when nested inside another form', () => {
    let originalConsoleError;

    beforeAll(() => {
      // eslint-disable-next-line no-console
      originalConsoleError = console.error;

      // eslint-disable-next-line no-console
      console.error = (message: string) => {
        if (!JSON.stringify(message || '').includes('Warning: validateDOMNesting')) {
          originalConsoleError(message);
        }
      };
    });

    afterAll(() => {
      // eslint-disable-next-line no-console
      console.error = originalConsoleError;
    });

    it('does not submit surrounding form when modal form is submitted', async () => {
      const onSubmitOuterForm = jest.fn((e: React.FormEvent) => e.preventDefault());
      const onSubmit = jest.fn();

      render(<form onSubmit={onSubmitOuterForm}>{renderModalForm(true, onSubmit)}</form>);

      (await screen.findByRole('button', { name: 'Submit' })).click();

      await waitFor(() => {
        expect(onSubmit).toHaveBeenCalled();
      });

      expect(onSubmitOuterForm).not.toHaveBeenCalled();
    });
  });

  it('calls onCancel when form is cancelled', async () => {
    const onCancel = jest.fn();
    const onSubmit = jest.fn();

    render(renderModalForm(true, onSubmit, onCancel));

    (await screen.findByRole('button', { name: 'Cancel' })).click();

    await waitFor(() => {
      expect(onCancel).toHaveBeenCalled();
    });

    expect(onSubmit).not.toHaveBeenCalled();
  });
});
