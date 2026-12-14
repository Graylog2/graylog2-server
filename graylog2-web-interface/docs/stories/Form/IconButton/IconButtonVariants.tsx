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

import { IconButton } from 'components/common';

import { Token } from '../../Foundation/shared';
import SpecGrid, { SpecCard, SpecPreview, SpecRow } from '../../Foundation/SpecGrid';

// When to use each icon button variant, see the Variants section of the IconButton page.

const VARIANTS = [
  {
    variant: 'filled',
    title: 'Filled',
    preview: (
      <SpecRow>
        <IconButton name="add" title="Add" bsStyle="primary" variant="filled" />
        <IconButton name="delete" title="Delete" bsStyle="danger" variant="filled" />
      </SpecRow>
    ),
    description:
      'The highest emphasis, for the main action of a compact area when there is no room for a label. Rare: the main action of a view usually needs a Button with a label.',
    examples: 'Add in a compact toolbar',
  },
  {
    variant: 'light',
    title: 'Light',
    preview: (
      <SpecRow>
        <IconButton name="arrow_back" title="Back" variant="light" />
        <IconButton name="edit" title="Edit" bsStyle="primary" variant="light" />
        <IconButton name="delete" title="Delete" bsStyle="danger" variant="light" />
      </SpecRow>
    ),
    description:
      'Secondary emphasis, for icon actions next to light buttons or standing on their own, such as the back button of the page header.',
    examples: 'Back, Edit, Refresh',
  },
  {
    variant: 'outlined',
    title: 'Outlined',
    preview: (
      <SpecRow>
        <IconButton name="more_horiz" title="More actions" variant="outlined" />
        <IconButton name="delete" title="Delete" bsStyle="danger" variant="outlined" />
      </SpecRow>
    ),
    description:
      'Low emphasis, for icon actions next to outlined buttons, so the group looks the same. Outlined icon buttons are gray or red, never blue.',
    examples: 'More actions, Copy, Delete next to outlined buttons',
  },
  {
    variant: 'subtle',
    title: 'Subtle',
    preview: (
      <SpecRow>
        <IconButton name="close" title="Close" variant="subtle" />
        <IconButton name="content_copy" title="Copy" variant="subtle" />
        <IconButton name="delete" title="Delete" bsStyle="danger" variant="subtle" />
      </SpecRow>
    ),
    description:
      'The lowest emphasis, for actions that repeat on every row or card, and for close buttons. Without a background or border, many of them don’t clutter the page.',
    examples: 'Close, Copy, row actions in tables',
  },
] as const;

/** When to use the filled, light, outlined and subtle icon button variants. */
const IconButtonVariants = () => (
  <SpecGrid minColumnWidth={220}>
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

export default IconButtonVariants;
