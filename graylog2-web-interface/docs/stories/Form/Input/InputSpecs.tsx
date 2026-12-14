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

// Spec grids of the Input page, see Foundation/SpecGrid.tsx.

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

export const InputTypesSpec = () => (
  <SpecGrid minColumnWidth={240}>
    <SpecCard
      label={<Token>type=&quot;text&quot;</Token>}
      preview={preview(<Input id="spec-type-text" type="text" label="Title" defaultValue="Firewall logs" />)}
      title="Text">
      Single-line values. <code>password</code>, <code>email</code>, <code>number</code>, <code>tel</code> and{' '}
      <code>file</code> render the same field with the matching browser input.
    </SpecCard>
    <SpecCard
      label={<Token>type=&quot;textarea&quot;</Token>}
      preview={preview(
        <Input
          id="spec-type-textarea"
          type="textarea"
          label="Description"
          rows={2}
          defaultValue="Perimeter firewalls"
        />,
      )}
      title="Textarea">
      Values that span several lines, e.g. descriptions.
    </SpecCard>
    <SpecCard
      label={<Token>type=&quot;select&quot;</Token>}
      preview={preview(
        <Input id="spec-type-select" type="select" label="Index set" defaultValue="default">
          <option value="default">Default index set</option>
          <option value="archive">Archive</option>
        </Input>,
      )}
      title="Native select">
      A short list of options. For search, multiple values or long lists use the Select component.
    </SpecCard>
    <SpecCard
      label={<Token>addonAfter / buttonAfter</Token>}
      preview={preview(
        <Input id="spec-type-addon" type="number" label="Retention" defaultValue={30} addonAfter="days" />,
      )}
      title="Addon">
      A unit after the field with <code>addonAfter</code>, or a related action, e.g. a Test button, with{' '}
      <code>buttonAfter</code>.
    </SpecCard>
  </SpecGrid>
);

export const InputStatesSpec = () => (
  <SpecGrid minColumnWidth={240}>
    <SpecCard
      label={<Token>default</Token>}
      preview={preview(<Input id="spec-state-default" type="text" label="Title" placeholder="e.g. Firewall logs" />)}
      title="Default"
      meta="input.background, input.border, input.placeholder">
      The placeholder shows an example value, not the label. It uses the secondary text color.
    </SpecCard>
    <SpecCard
      label={<Token>help</Token>}
      preview={preview(
        <Input
          id="spec-state-help"
          type="text"
          label="Title"
          defaultValue="Firewall logs"
          help="Shown in the stream list."
        />,
      )}
      title="Help text">
      Explains the field below it. Keep it to one sentence.
    </SpecCard>
    <SpecCard
      label={<Token>error</Token>}
      preview={preview(
        <Input id="spec-state-error" type="text" label="Title" defaultValue="" error="Enter a title for the stream." />,
      )}
      title="Error"
      meta="input.borderError, input.boxShadowError">
      Says what is wrong and how to fix it, under 160 characters. Shown after the user leaves the field, never before
      they touch it. The field keeps the user&apos;s input.
    </SpecCard>
    <SpecCard
      label={<Token>disabled</Token>}
      preview={preview(
        <Input id="spec-state-disabled" type="text" label="Title" defaultValue="Firewall logs" disabled />,
      )}
      title="Disabled"
      meta="input.backgroundDisabled, text.disabled">
      The value can&apos;t be changed. Prefer hiding fields that never apply.
    </SpecCard>
    <SpecCard
      label={<Token>required</Token>}
      preview={preview(<Input id="spec-state-required" type="text" label="Title" required />)}
      title="Required">
      Set <code>required</code> and Input adds <code>RequiredMarker</code> to the label. Optional fields stay unmarked.
    </SpecCard>
    <SpecCard
      label={<Token>focus</Token>}
      preview={preview(<Input id="spec-state-focus" type="text" label="Title" defaultValue="Firewall logs" />)}
      title="Focus"
      meta="input.borderFocus, input.boxShadow">
      Click the field to see the focus border and the 3px ring.
    </SpecCard>
  </SpecGrid>
);
