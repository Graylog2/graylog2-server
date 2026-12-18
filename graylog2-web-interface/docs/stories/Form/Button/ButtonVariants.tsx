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

import { Button } from 'components/bootstrap';

import { Token } from '../../Foundation/shared';
import SpecGrid, { SpecCard, SpecPreview, SpecRow } from '../../Foundation/SpecGrid';

// When to use each button variant, see the Variants section of the Button page.

const VARIANTS = [
  {
    variant: 'filled',
    title: 'Filled',
    preview: (
      <SpecRow>
        <Button bsStyle="primary">Create stream</Button>
        <Button bsStyle="danger">Delete</Button>
      </SpecRow>
    ),
    description:
      'The highest emphasis, for the main action of a view, modal or section. Use blue for that action and red to confirm a destructive one, e.g. in a confirmation dialog. Use one filled button per area.',
    examples: 'Create stream, Save changes, Delete in a confirmation dialog',
  },
  {
    variant: 'light',
    title: 'Light',
    preview: (
      <SpecRow>
        <Button variant="light">Cancel</Button>
        <Button variant="light" leftIcon="download">
          Export
        </Button>
        <Button bsStyle="danger" variant="light">
          Remove
        </Button>
      </SpecRow>
    ),
    description:
      'Secondary emphasis, for supporting actions next to a filled button or in a toolbar. Use red light buttons for repeated or lower-risk destructive actions, such as removing an item from a list.',
    examples: 'Cancel, Export, Add filter, Remove',
  },
  {
    variant: 'outlined',
    title: 'Outlined',
    preview: (
      <SpecRow>
        <Button variant="outlined">Reset filters</Button>
        <Button bsStyle="danger" variant="outlined">
          Clear
        </Button>
      </SpecRow>
    ),
    description:
      'The lowest emphasis, for optional actions in dense layouts or next to other buttons, where a background would add noise. Outlined buttons are gray or red, never blue.',
    examples: 'Reset filters, Show details, Copy ID',
  },
] as const;

/** When to use the filled, light and outlined button variants. */
const ButtonVariants = () => (
  <SpecGrid minColumnWidth={260}>
    {VARIANTS.map(({ variant, title, preview, description, examples }) => (
      <SpecCard
        key={variant}
        label={<Token>{`variant="${variant}"`}</Token>}
        preview={
          <SpecPreview $centered $height={96}>
            {preview}
          </SpecPreview>
        }
        title={<strong>{title}</strong>}
        footer={`Examples: ${examples}`}>
        {description}
      </SpecCard>
    ))}
  </SpecGrid>
);

export default ButtonVariants;
