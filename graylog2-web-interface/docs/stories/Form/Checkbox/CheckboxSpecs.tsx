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

import { Checkbox, Input } from 'components/bootstrap';

import { Token } from '../../Foundation/shared';
import SpecGrid, { SpecCard, SpecPreview } from '../../Foundation/SpecGrid';

// Spec grids of the Checkbox page, see Foundation/SpecGrid.tsx.

const noop = () => {};

// The previews fill the card, like a field in a form. Input's own bottom margin is removed.
const Field = styled.div`
  width: 100%;

  .form-group {
    margin-bottom: 0;
  }
`;

const preview = (field: React.ReactNode) => (
  <SpecPreview $centered $height={110}>
    <Field>{field}</Field>
  </SpecPreview>
);

const LABEL = 'Remove matches from default stream';

export const CheckboxStatesSpec = () => (
  <SpecGrid minColumnWidth={240}>
    <SpecCard
      label={<Token>unchecked</Token>}
      preview={preview(<Input id="spec-checkbox-unchecked" type="checkbox" label={LABEL} />)}
      title="Unchecked">
      The option is off.
    </SpecCard>
    <SpecCard
      label={<Token>checked</Token>}
      preview={preview(<Input id="spec-checkbox-checked" type="checkbox" label={LABEL} defaultChecked />)}
      title="Checked">
      The option is on.
    </SpecCard>
    <SpecCard
      label={<Token>indeterminate</Token>}
      preview={preview(
        <Checkbox id="spec-checkbox-indeterminate" indeterminate onChange={noop}>
          Select all
        </Checkbox>,
      )}
      title="Indeterminate">
      Only for a checkbox that selects a list, when some items are selected. Pass <code>indeterminate</code> to the
      Checkbox component.
    </SpecCard>
    <SpecCard
      label={<Token>help</Token>}
      preview={preview(
        <Input id="spec-checkbox-help" type="checkbox" label={LABEL} help="Messages only show up in this stream." />,
      )}
      title="Help text">
      Explains the consequence of the option, below it.
    </SpecCard>
    <SpecCard
      label={<Token>error</Token>}
      preview={preview(
        <Input
          id="spec-checkbox-error"
          type="checkbox"
          label="I accept the terms"
          error="Accept the terms to continue."
        />,
      )}
      title="Error"
      meta="input.borderError">
      Only when the box must be checked to continue. The label keeps its color.
    </SpecCard>
    <SpecCard
      label={<Token>disabled</Token>}
      preview={preview(
        <>
          <Input id="spec-checkbox-disabled" type="checkbox" label="Off" disabled />
          <Input id="spec-checkbox-disabled-checked" type="checkbox" label="On" defaultChecked disabled />
        </>,
      )}
      title="Disabled"
      meta="text.disabled">
      The option can&apos;t be changed, checked or not.
    </SpecCard>
  </SpecGrid>
);
