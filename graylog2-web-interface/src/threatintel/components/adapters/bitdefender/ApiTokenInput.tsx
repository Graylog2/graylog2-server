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
import React, { useState } from 'react';

import { Button, Input } from 'components/bootstrap';
import type { ValidationState } from 'components/common/types';

import type { ApiTokenValue } from './bitdefenderConfig';
import { apiTokenFromInput } from './bitdefenderConfig';

type Props = {
  value: ApiTokenValue | undefined;
  onChange: (nextValue: ApiTokenValue) => void;
  help: React.ReactElement | string;
  validationState: ValidationState;
};

/**
 * Input for the encrypted Bitdefender API token. An existing token is never sent back to the browser, so the
 * user can only keep it or replace it.
 */
const ApiTokenInput = ({ value, onChange, help, validationState }: Props) => {
  const [isCreate] = useState(() => !value?.keep_value);
  const [showResetButton, setShowResetButton] = useState(!!value?.keep_value);

  const toggleReset = () => {
    if (showResetButton) {
      onChange({ delete_value: true });
      setShowResetButton(false);

      return;
    }

    onChange({ keep_value: true });
    setShowResetButton(true);
  };

  if (showResetButton) {
    return (
      <Input id="api_token" label="API Token" labelClassName="col-sm-3" wrapperClassName="col-sm-9" help={help}>
        <Button onClick={toggleReset}>Reset token</Button>
      </Input>
    );
  }

  return (
    <Input
      type="password"
      id="api_token"
      name="api_token"
      label="API Token"
      autoComplete="new-password"
      buttonAfter={
        !isCreate ? (
          <Button type="button" onClick={toggleReset}>
            Undo Reset
          </Button>
        ) : undefined
      }
      onChange={({ target }: React.ChangeEvent<HTMLInputElement>) => onChange(apiTokenFromInput(target.value))}
      help={help}
      bsStyle={validationState}
      value={value?.set_value ?? ''}
      labelClassName="col-sm-3"
      wrapperClassName="col-sm-9"
      required
    />
  );
};

export default ApiTokenInput;
