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
import styled from 'styled-components';

import { Input } from 'components/bootstrap';

import { Token } from '../../Foundation/shared';
import SpecGrid, { SpecCard, SpecPreview } from '../../Foundation/SpecGrid';

// Spec grids of the Radio page, see Foundation/SpecGrid.tsx.

// The previews fill the card, like a field in a form. Input's own bottom margin is removed.
const Field = styled.div`
  width: 100%;

  .form-group {
    margin-bottom: 0;
  }
`;

const preview = (field: React.ReactNode) => (
  <SpecPreview $centered $height={130}>
    <Field>{field}</Field>
  </SpecPreview>
);

type GroupProps = {
  name: string;
  checked?: 'all' | 'any';
  disabled?: boolean;
  help?: string;
  error?: string;
};

const RadioGroup = ({
  name,
  checked = undefined,
  disabled = false,
  help = undefined,
  error = undefined,
}: GroupProps) => (
  <Input id={name} label="Matching type" help={help} error={error}>
    <Input
      id={`${name}-all`}
      name={name}
      type="radio"
      label="Match all rules"
      defaultChecked={checked === 'all'}
      disabled={disabled}
      formGroupClassName=""
    />
    <Input
      id={`${name}-any`}
      name={name}
      type="radio"
      label="Match any rule"
      defaultChecked={checked === 'any'}
      disabled={disabled}
      formGroupClassName=""
    />
  </Input>
);

export const RadioStatesSpec = () => (
  <SpecGrid minColumnWidth={240}>
    <SpecCard
      label={<Token>checked</Token>}
      preview={preview(<RadioGroup name="spec-radio-checked" checked="all" />)}
      title="Default">
      One option is selected. Preselect the most common or the safest option.
    </SpecCard>
    <SpecCard
      label={<Token>unchecked</Token>}
      preview={preview(<RadioGroup name="spec-radio-unchecked" />)}
      title="Nothing selected">
      Only when users must decide themselves. Once they pick an option, they can&apos;t clear the choice.
    </SpecCard>
    <SpecCard
      label={<Token>help</Token>}
      preview={preview(
        <RadioGroup name="spec-radio-help" checked="all" help="Messages must match every rule of the stream." />,
      )}
      title="Help text">
      Explains the choice, below the group.
    </SpecCard>
    <SpecCard
      label={<Token>error</Token>}
      preview={preview(<RadioGroup name="spec-radio-error" error="Choose a matching type." />)}
      title="Error"
      meta="input.borderError">
      Only when no option was preselected and users skipped the group.
    </SpecCard>
    <SpecCard
      label={<Token>disabled</Token>}
      preview={preview(<RadioGroup name="spec-radio-disabled" checked="any" disabled />)}
      title="Disabled"
      meta="text.disabled">
      The choice can&apos;t be changed. Disable the whole group, not single options.
    </SpecCard>
  </SpecGrid>
);
