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
import { useCallback, useMemo, useState } from 'react';
import styled from 'styled-components';
import * as Immutable from 'immutable';

import { Button, Input } from 'components/bootstrap';
import Select from 'components/common/Select';
import Spinner from 'components/common/Spinner';
import useInputTypes from 'components/inputs/useInputTypes';

const LoaderContainer = styled.div`
  display: flex;
  flex-wrap: wrap;

  .form-group {
    margin: 0 15px 0 0;
  }
`;

const SelectContainer = styled.div`
  min-width: 400px;
`;

type InputType = {
  id: string;
  title: string;
  type: string;
};

const _sortByTitle = (input1: InputType, input2: InputType) => input1.title.localeCompare(input2.title);

type Props = {
  disabled?: boolean;
  inputs?: Immutable.Map<string, InputType>;
  preselectedInputId?: string;
  onLoadMessage?: (inputId: string) => any;
  title: string;
};

const InputDropdown = ({
  disabled = false,
  inputs = Immutable.Map(),
  onLoadMessage = () => {},
  preselectedInputId = undefined,
  title,
}: Props) => {
  const inputTypes = useInputTypes();
  const [selectedInput, setSelectedInput] = useState<string | undefined>(preselectedInputId);
  const _onLoadMessage = useCallback(() => onLoadMessage(selectedInput), [onLoadMessage, selectedInput]);
  const preselectedInput = useMemo(() => inputs?.get(preselectedInputId), [inputs, preselectedInputId]);

  const formatOption = (input: InputType) => ({
    label: `${input.title} (${inputTypes?.[input.type] ?? 'Unknown Input Type'})`,
    value: input.id,
  });

  // When an input is pre-selected, show a static dropdown
  if (preselectedInput) {
    return (
      <LoaderContainer>
        <Input id={`${preselectedInput.type}-select`}>
          <SelectContainer>
            <Select
              inputId={`${preselectedInput.type}-select`}
              aria-label="server input select"
              options={[formatOption(preselectedInput)]}
              value={preselectedInput.id}
              onChange={() => {}}
              clearable={false}
              disabled
            />
          </SelectContainer>
        </Input>

        <Button bsStyle="default" disabled={!selectedInput} onClick={_onLoadMessage}>
          {title}
        </Button>
      </LoaderContainer>
    );
  }

  if (inputs) {
    return (
      <LoaderContainer>
        <Input id="placeholder-select">
          <SelectContainer>
            <Select
              inputId="placeholder-select"
              aria-label="server input select"
              options={inputs.sort(_sortByTitle).map(formatOption).toArray()}
              value={selectedInput}
              onChange={setSelectedInput}
              placeholder="Select an Input"
              clearable={false}
            />
          </SelectContainer>
        </Input>

        <Button bsStyle="default" disabled={disabled || !selectedInput} onClick={_onLoadMessage}>
          {title}
        </Button>
      </LoaderContainer>
    );
  }

  return <Spinner />;
};

export default InputDropdown;
