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
import { useState } from 'react';
import { act, render, screen, waitFor } from 'wrappedTestingLibrary';
import userEvent from '@testing-library/user-event';

import InputForm from './InputForm';

jest.mock('components/inputs', () => ({
  __esModule: true,
  NodeOrGlobalSelect: () => null,
}));

// Opens the form like EditInputButton: the form is only mounted while it is shown.
const SUT = ({ handleSubmit }: { handleSubmit: () => PromiseLike<unknown> }) => {
  const [show, setShow] = useState(false);

  return (
    <>
      <button type="button" onClick={() => setShow(true)}>
        Edit input
      </button>
      {show && (
        <InputForm
          setShowModal={setShow}
          configFields={{}}
          title="Editing input"
          typeName="org.graylog2.inputs.raw.tcp.RawTCPInput"
          includeTitleField={false}
          handleSubmit={handleSubmit}
          submitButtonText="Update input"
        />
      )}
    </>
  );
};

describe('InputForm', () => {
  it('does not close a reopened form when the request of the cancelled one completes', async () => {
    let resolveFirstRequest: () => void;
    const firstRequest = new Promise<void>((resolve) => {
      resolveFirstRequest = resolve;
    });
    const handleSubmit = jest.fn().mockReturnValueOnce(firstRequest);
    render(<SUT handleSubmit={handleSubmit} />);

    await userEvent.click(screen.getByRole('button', { name: /edit input/i }));
    await userEvent.click(await screen.findByRole('button', { name: /update input/i }));
    await userEvent.click(screen.getByRole('button', { name: /cancel/i }));
    await waitFor(() => expect(screen.queryByRole('heading', { name: /editing input/i })).not.toBeInTheDocument());

    await userEvent.click(screen.getByRole('button', { name: /edit input/i }));
    await screen.findByRole('heading', { name: /editing input/i });

    await act(async () => resolveFirstRequest());

    expect(screen.getByRole('heading', { name: /editing input/i })).toBeInTheDocument();
  });
});
