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

import { Button, SegmentedControl } from 'components/bootstrap';
import { BUTTON_HEIGHTS } from 'components/bootstrap/Button';
import { SEGMENTED_CONTROL_SIZES } from 'components/bootstrap/SegmentedControl';

import { Token } from '../../Foundation/shared';
import SpecGrid, { SpecCard, SpecPreview, SpecRow } from '../../Foundation/SpecGrid';

// Spec grids of the SegmentedControl page, see Foundation/SpecGrid.tsx.

const DATA = [
  { label: 'Option 1', value: 'option-1' },
  { label: 'Option 2', value: 'option-2' },
];

const SIZE_USAGE: Record<(typeof SEGMENTED_CONTROL_SIZES)[number], string> = {
  sm: 'Next to small buttons, the default button size.',
  md: 'Next to medium buttons.',
  lg: 'Next to large buttons.',
};

export const SegmentedControlSizesSpec = () => (
  <SpecGrid minColumnWidth={340}>
    {SEGMENTED_CONTROL_SIZES.map((size) => (
      <SpecCard
        key={size}
        label={<Token>{`size="${size}"`}</Token>}
        preview={
          <SpecPreview $centered $height={88}>
            <SpecRow>
              <SegmentedControl data={DATA} defaultValue="option-1" size={size} />
              <Button bsSize={size} variant="light">
                Button
              </Button>
            </SpecRow>
          </SpecPreview>
        }
        title={`${Math.round(parseFloat(BUTTON_HEIGHTS[size]))} px high${size === 'md' ? ' (default)' : ''}`}
        meta={`Same height and text size as a ${size} button`}>
        {SIZE_USAGE[size]}
      </SpecCard>
    ))}
  </SpecGrid>
);

const STATES = [
  {
    name: 'Default',
    disabled: false,
    usage: 'One segment is always selected. Selecting another takes effect right away.',
  },
  {
    name: 'Disabled',
    disabled: true,
    usage: "When the choices don't apply in the current context. Explain why nearby.",
  },
];

export const SegmentedControlStatesSpec = () => (
  <SpecGrid minColumnWidth={260}>
    {STATES.map(({ name, disabled, usage }) => (
      <SpecCard
        key={name}
        label={disabled ? <Token>disabled</Token> : undefined}
        preview={
          <SpecPreview $centered $height={88}>
            <SegmentedControl data={DATA} defaultValue="option-1" disabled={disabled} />
          </SpecPreview>
        }
        title={<strong>{name}</strong>}>
        {usage}
      </SpecCard>
    ))}
  </SpecGrid>
);
