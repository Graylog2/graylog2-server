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

import { requiredTextField, textField } from 'fixtures/configurationforms';

import ConfigurationForm from './ConfigurationForm';

describe('ConfigurationForm', () => {
  const SUT = ({ submitAction }: { submitAction: () => void }) => {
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
          values={{}}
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

  it('keeps an optional field before a required field when positions are equal', async () => {
    const configFields = {
      optional_first: {
        ...textField,
        human_name: 'Optional first',
        position: 1,
      },
      required_second: {
        ...requiredTextField,
        human_name: 'Required second',
        position: 1,
      },
      optional_default: {
        ...textField,
        human_name: 'Optional default',
        position: undefined,
      },
      required_default: {
        ...requiredTextField,
        human_name: 'Required default',
        position: 100,
      },
    };

    render(
      <ConfigurationForm
        submitAction={jest.fn()}
        title="Edit entity"
        typeName="placeholder"
        configFields={configFields}
        includeTitleField={false}
        initialShow
      />,
    );

    const renderedInputs = await screen.findAllByRole('textbox');

    expect(renderedInputs.map((input) => input.getAttribute('name'))).toEqual([
      'configuration[optional_first]',
      'configuration[required_second]',
      'configuration[optional_default]',
      'configuration[required_default]',
    ]);
  });

  it('orders fields by position including 0 and defaults absent positions to 100', async () => {
    const configFields = {
      after_default: {
        ...requiredTextField,
        human_name: 'After default',
        position: 150,
      },
      absent_position: {
        ...textField,
        human_name: 'Absent position',
        position: undefined,
      },
      position_one: {
        ...requiredTextField,
        human_name: 'Position one',
        position: 1,
      },
      position_zero: {
        ...textField,
        human_name: 'Position zero',
        position: 0,
      },
    };

    render(
      <ConfigurationForm
        submitAction={jest.fn()}
        title="Edit entity"
        typeName="placeholder"
        configFields={configFields}
        includeTitleField={false}
        initialShow
      />,
    );

    const renderedInputs = await screen.findAllByRole('textbox');

    expect(renderedInputs.map((input) => input.getAttribute('name'))).toEqual([
      'configuration[position_zero]',
      'configuration[position_one]',
      'configuration[absent_position]',
      'configuration[after_default]',
    ]);
  });
});
