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

import { SearchDecorators } from '@graylog/server-api';

import { textField } from 'fixtures/configurationforms';
import selectEvent from 'helpers/selectEvent';
import { asMock } from 'helpers/mocking';
import FetchError from 'logic/errors/FetchError';

import AddDecoratorButton from './AddDecoratorButton';

jest.mock('@graylog/server-api', () => ({
  SearchDecorators: { validateConfiguration: jest.fn() },
}));

const decoratorTypes = {
  link: {
    type: 'link',
    name: 'Link Decorator',
    human_name: 'Link Decorator',
    requested_configuration: { link_url: { ...textField, human_name: 'URL template' } },
    link_to_docs: '',
  },
};

describe('AddDecoratorButton', () => {
  const submitDecorator = async () => {
    await selectEvent.chooseOption('Select decorator', 'Link Decorator');
    await userEvent.click(await screen.findByRole('button', { name: /create/i }));
  };

  it('creates the decorator if its configuration is valid', async () => {
    asMock(SearchDecorators.validateConfiguration).mockResolvedValue(undefined);
    const onCreate = jest.fn();

    render(<AddDecoratorButton decoratorTypes={decoratorTypes} nextOrder={0} onCreate={onCreate} />);

    await submitDecorator();

    await waitFor(() =>
      expect(onCreate).toHaveBeenCalledWith(
        expect.objectContaining({ type: 'link', config: { link_url: 'foobar' }, order: 0 }),
      ),
    );

    expect(screen.queryByRole('button', { name: /create/i })).not.toBeInTheDocument();
  });

  it('keeps the form open and shows the error below it if the configuration is invalid', async () => {
    asMock(SearchDecorators.validateConfiguration).mockRejectedValue(
      new FetchError('Bad Request', 400, { message: 'URL template is invalid' }),
    );
    const onCreate = jest.fn();

    render(<AddDecoratorButton decoratorTypes={decoratorTypes} nextOrder={0} onCreate={onCreate} />);

    await submitDecorator();

    await screen.findByText('URL template is invalid');

    expect(onCreate).not.toHaveBeenCalled();
    expect(screen.getByRole('button', { name: /create/i })).toBeInTheDocument();
  });
});
