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

import React, { useRef } from 'react';
import { screen, render, waitFor } from 'wrappedTestingLibrary';
import userEvent from '@testing-library/user-event';

import ConfigurationForm from './ConfigurationForm';
import type { ConfigurationField } from './types';

describe('ConfigurationForm', () => {
  const SUT = ({
    submitAction,
    configFields = undefined,
    values = {},
  }: {
    submitAction: () => void | PromiseLike<unknown>;
    configFields?: { [key: string]: ConfigurationField };
    values?: { [key: string]: unknown };
  }) => {
    const formRef = useRef(undefined);
    const openForm = () => formRef?.current?.open();

    return (
      <>
        <ConfigurationForm
          submitAction={submitAction}
          title="Edit entity"
          titleValue="Entity title"
          ref={formRef}
          submitButtonText="Update entity"
          typeName="placeholder"
          cancelAction={() => {}}
          values={values}
          configFields={configFields}
        />
        <button type="button" onClick={openForm}>
          Open modal
        </button>
      </>
    );
  };

  it('should close modal on save', async () => {
    const submitAction = jest.fn();

    render(<SUT submitAction={submitAction} />);

    await userEvent.click(
      await screen.findByRole('button', {
        name: /open modal/i,
      }),
    );

    await screen.findByRole('heading', {
      name: /edit entity/i,
    });

    await userEvent.click(
      await screen.findByRole('button', {
        name: /update entity/i,
      }),
    );

    await waitFor(() => expect(submitAction).toHaveBeenCalledTimes(1));

    await waitFor(() =>
      expect(
        screen.queryByRole('heading', {
          name: /edit entity/i,
        }),
      ).not.toBeInTheDocument(),
    );
  });

  describe('advanced fields', () => {
    const textField = (
      humanName: string,
      { isAdvanced = false, isOptional = true, defaultValue = '' } = {},
    ): ConfigurationField => ({
      additional_info: {},
      attributes: [],
      default_value: defaultValue,
      description: '',
      human_name: humanName,
      is_encrypted: false,
      is_optional: isOptional,
      is_advanced: isAdvanced,
      position: 100,
      type: 'text',
    });

    const fields = {
      bind_address: textField('Bind address'),
      bearer_token: textField('Bearer token', { isAdvanced: true }),
    };

    const openForm = async () => {
      await userEvent.click(await screen.findByRole('button', { name: /open modal/i }));
      await screen.findByRole('heading', { name: /edit entity/i });
    };

    const advancedToggle = () => screen.getByRole('button', { name: /advanced configuration/i });
    const submit = () => userEvent.click(screen.getByRole('button', { name: /update entity/i }));

    it('groups advanced fields into a collapsed section', async () => {
      render(<SUT submitAction={jest.fn()} configFields={fields} />);

      await openForm();

      expect(screen.getByLabelText(/bind address/i)).toBeVisible();
      expect(screen.getByLabelText(/bearer token/i)).not.toBeVisible();
      expect(advancedToggle()).toHaveAttribute('aria-expanded', 'false');

      await userEvent.click(advancedToggle());

      expect(advancedToggle()).toHaveAttribute('aria-expanded', 'true');
      expect(screen.getByLabelText(/bearer token/i)).toBeVisible();
    });

    it('submits values of advanced fields', async () => {
      const submitAction = jest.fn();
      render(<SUT submitAction={submitAction} configFields={fields} />);

      await openForm();
      await userEvent.type(screen.getByLabelText(/bind address/i), '0.0.0.0');
      await userEvent.click(advancedToggle());
      await userEvent.type(screen.getByLabelText(/bearer token/i), 'secret');
      await submit();

      await waitFor(() =>
        expect(submitAction).toHaveBeenCalledWith(
          expect.objectContaining({
            configuration: expect.objectContaining({ bind_address: '0.0.0.0', bearer_token: 'secret' }),
          }),
        ),
      );
    });

    it('does not render the section without advanced fields', async () => {
      render(<SUT submitAction={jest.fn()} configFields={{ bind_address: textField('Bind address') }} />);

      await openForm();

      expect(screen.getByLabelText(/bind address/i)).toBeInTheDocument();
      expect(screen.queryByRole('button', { name: /advanced configuration/i })).not.toBeInTheDocument();
    });

    it('keeps a mandatory advanced field without a default value in the main section', async () => {
      render(
        <SUT
          submitAction={jest.fn()}
          configFields={{
            bind_address: textField('Bind address'),
            api_key: textField('API key', { isAdvanced: true, isOptional: false }),
          }}
        />,
      );

      await openForm();

      expect(screen.getByLabelText(/api key/i)).toBeVisible();
      expect(screen.queryByRole('button', { name: /advanced configuration/i })).not.toBeInTheDocument();
    });

    it('opens the section when an advanced field has a value that differs from its default', async () => {
      render(<SUT submitAction={jest.fn()} configFields={fields} values={{ bearer_token: 'secret' }} />);

      await openForm();

      expect(advancedToggle()).toHaveAttribute('aria-expanded', 'true');
      expect(screen.getByLabelText(/bearer token/i)).toBeVisible();
    });

    it('opens the section instead of submitting when a collapsed field is invalid', async () => {
      const submitAction = jest.fn();
      render(
        <SUT
          submitAction={submitAction}
          configFields={{
            bind_address: textField('Bind address'),
            max_size: textField('Max size', { isAdvanced: true, isOptional: false, defaultValue: '1024' }),
          }}
        />,
      );

      await openForm();
      await userEvent.click(advancedToggle());
      await userEvent.clear(screen.getByLabelText(/max size/i));
      await userEvent.click(advancedToggle());

      expect(screen.getByLabelText(/max size/i)).not.toBeVisible();

      await submit();

      await waitFor(() => expect(screen.getByLabelText(/max size/i)).toBeVisible());

      expect(advancedToggle()).toHaveAttribute('aria-expanded', 'true');
      expect(submitAction).not.toHaveBeenCalled();
    });
  });

  describe('asynchronous submit', () => {
    const openAndSubmit = async () => {
      await userEvent.click(await screen.findByRole('button', { name: /open modal/i }));
      await screen.findByRole('heading', { name: /edit entity/i });
      await userEvent.click(screen.getByRole('button', { name: /update entity/i }));
    };

    it('keeps the modal open when the submit action rejects', async () => {
      const submitAction = jest.fn(() => Promise.reject(new Error('Mandatory configuration field is missing')));
      render(<SUT submitAction={submitAction} />);

      await openAndSubmit();

      await waitFor(() => expect(submitAction).toHaveBeenCalledTimes(1));
      await waitFor(() => expect(screen.getByRole('button', { name: /update entity/i })).toBeEnabled());

      expect(screen.getByRole('heading', { name: /edit entity/i })).toBeInTheDocument();
    });

    it('keeps the modal open when a promise-like submit result rejects', async () => {
      // Requests return a `CancellablePromise`, which is not an instance of `Promise`.
      const rejected = Promise.reject(new Error('Mandatory configuration field is missing'));
      rejected.catch(() => {});
      const thenable: PromiseLike<unknown> = { then: (onFulfilled, onRejected) => rejected.then(onFulfilled, onRejected) };
      const submitAction = jest.fn(() => thenable);
      render(<SUT submitAction={submitAction} />);

      await openAndSubmit();

      await waitFor(() => expect(screen.getByRole('button', { name: /update entity/i })).toBeEnabled());

      expect(screen.getByRole('heading', { name: /edit entity/i })).toBeInTheDocument();
    });

    it('opens the advanced section and focuses the field when the server rejects a field in it', async () => {
      const submitAction = jest.fn(() =>
        Promise.reject(new Error('Mandatory configuration field "bearer_token" is missing or has the wrong data type')),
      );
      render(
        <SUT
          submitAction={submitAction}
          configFields={{
            bind_address: {
              additional_info: {},
              attributes: [],
              default_value: '',
              description: '',
              human_name: 'Bind address',
              is_encrypted: false,
              is_optional: true,
              position: 100,
              type: 'text',
            },
            bearer_token: {
              additional_info: {},
              attributes: [],
              default_value: '',
              description: '',
              human_name: 'Bearer token',
              is_encrypted: false,
              is_optional: true,
              is_advanced: true,
              position: 100,
              type: 'text',
            },
          }}
        />,
      );

      await openAndSubmit();

      await waitFor(() =>
        expect(screen.getByRole('button', { name: /advanced configuration/i })).toHaveAttribute('aria-expanded', 'true'),
      );

      expect(screen.getByLabelText(/bearer token/i)).toBeVisible();
      await waitFor(() => expect(screen.getByLabelText(/bearer token/i)).toHaveFocus());
    });

    it('closes the modal when the submit action resolves', async () => {
      const submitAction = jest.fn(() => Promise.resolve());
      render(<SUT submitAction={submitAction} />);

      await openAndSubmit();

      await waitFor(() =>
        expect(screen.queryByRole('heading', { name: /edit entity/i })).not.toBeInTheDocument(),
      );
    });
  });
});
