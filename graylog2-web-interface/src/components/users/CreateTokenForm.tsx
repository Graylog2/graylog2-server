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
import styled from 'styled-components';

import { Button, ControlLabel, FormGroup, HelpBlock } from 'components/bootstrap';
import { Spinner, ISODurationInput, TextInput } from 'components/common';

import useTokenTTL from './useTokenTTL';

const TokenNameInput = styled(TextInput)`
  display: inline-block;
  width: 300px;
  vertical-align: middle;
`;

const StyledForm = styled.form`
  margin-top: 10px;

  &.form-inline > .form-group {
    margin-right: 10px;
  }

  .input-group {
    width: 300px;
  }
`;

type Props = {
  creatingToken?: boolean;
  disableForm?: boolean;
  onCreate: ({ tokenName, tokenTtl }: { tokenName: string; tokenTtl: string }) => void;
  forceDefaultTtl?: string;
  disableTtl?: boolean;
};

const CreateTokenForm = ({
  creatingToken = false,
  disableForm = false,
  forceDefaultTtl = undefined,
  disableTtl = false,
  onCreate,
}: Props) => {
  const [tokenName, setTokenName] = useState('');
  const [isTtlValid, setIsTtlValid] = useState(true);
  // Remounts the TTL input after creating a token, so it drops text which was never valid.
  const [ttlInputKey, setTtlInputKey] = useState(0);
  const { tokenTtl, setTokenTtl, resetTokenTtl } = useTokenTTL(forceDefaultTtl);

  const createToken = (event: React.SyntheticEvent) => {
    event.preventDefault();

    if (!isTtlValid) {
      return;
    }

    onCreate({ tokenName, tokenTtl });
    setTokenName('');
    resetTokenTtl();
    setIsTtlValid(true);
    setTtlInputKey((key) => key + 1);
  };

  const ttlValidator = (milliseconds: number) => milliseconds >= 60000;

  return (
    <StyledForm className="form-inline" onSubmit={createToken}>
      <FormGroup controlId="create-token-input">
        <ControlLabel>Token Name</ControlLabel>
        <TokenNameInput
          id="create-token-input"
          disabled={disableForm}
          placeholder="What is this token for?"
          value={tokenName}
          onChange={(event) => setTokenName((event.target as HTMLInputElement).value)}
        />
      </FormGroup>
      {!disableTtl && (
        <ISODurationInput
          key={ttlInputKey}
          id="token_creation_ttl"
          duration={tokenTtl}
          update={(value) => setTokenTtl(value)}
          onValidityChange={setIsTtlValid}
          label="Token TTL"
          help=""
          validator={ttlValidator}
          errorText="invalid (min: 1 minute)"
          disabled={disableForm}
          required
        />
      )}
      <Button
        id="create-token"
        disabled={disableForm || tokenName === '' || creatingToken || (!disableTtl && !isTtlValid)}
        type="submit"
        bsStyle="primary">
        {creatingToken ? <Spinner text="Creating..." /> : 'Create Token'}
      </Button>
      <HelpBlock>
        TTL Syntax Examples: for 60 seconds: PT60S, for 60 minutes: PT60M, for 24 hours: PT24H, for 30 days: P30D
      </HelpBlock>
    </StyledForm>
  );
};

export default CreateTokenForm;
