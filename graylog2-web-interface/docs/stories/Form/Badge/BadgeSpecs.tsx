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

import { Badge } from 'components/bootstrap';
import { BADGE_SIZES } from 'components/bootstrap/Badge';
import type { BadgeColor } from 'components/bootstrap/Badge';

import { Token } from '../../Foundation/shared';
import SpecGrid, { SpecCard, SpecPreview, SpecRow } from '../../Foundation/SpecGrid';

// Spec grids of the Badge page, see Foundation/SpecGrid.tsx.

const COLORS: Array<{ color: BadgeColor; name: string; label: string; usage: string }> = [
  { color: 'success', name: 'Green', label: 'Running', usage: 'Success: running, healthy or completed.' },
  { color: 'warning', name: 'Yellow', label: 'Paused', usage: 'Warning: paused or needs attention.' },
  { color: 'danger', name: 'Red', label: 'Failing', usage: 'Danger: failing, errors or counts that need action.' },
  { color: 'primary', name: 'Blue', label: 'Beta', usage: 'Information: lifecycle stages such as Beta.' },
  { color: 'gray', name: 'Gray', label: 'Deprecated', usage: 'Neutral: inactive, deprecated or plain categories.' },
];

/** Each color in the filled (default) and light variant. */
export const BadgeColorsSpec = () => (
  <SpecGrid>
    {COLORS.map(({ color, name, label, usage }) => (
      <SpecCard
        key={color}
        label={<Token>{`color="${color}"`}</Token>}
        preview={
          <SpecPreview $centered $height={72}>
            <SpecRow>
              <Badge color={color}>{label}</Badge>
              <Badge color={color} variant="light">
                {label}
              </Badge>
            </SpecRow>
          </SpecPreview>
        }
        title={name}
        meta="Filled and light">
        {usage}
      </SpecCard>
    ))}
  </SpecGrid>
);

const SIZE_TEXT: Record<(typeof BADGE_SIZES)[number], string> = {
  sm: 'Text: fonts.size.tiny (~13px)',
  md: 'Text: fonts.size.tiny (~13px)',
  lg: 'Text: fonts.size.small (~14px)',
};

const SIZE_USAGE: Record<(typeof BADGE_SIZES)[number], string> = {
  sm: 'Dense layouts, e.g. next to a page title or in table cells.',
  md: 'The default. Most badges.',
  lg: 'Next to large text, or where the badge needs more weight.',
};

export const BadgeSizesSpec = () => (
  <SpecGrid>
    {BADGE_SIZES.map((size) => (
      <SpecCard
        key={size}
        label={<Token>{`size="${size}"`}</Token>}
        preview={
          <SpecPreview $centered $height={72}>
            <Badge color="primary" size={size}>
              Badge
            </Badge>
          </SpecPreview>
        }
        title={size === 'md' ? 'md (default)' : size}
        meta={SIZE_TEXT[size]}>
        {SIZE_USAGE[size]}
      </SpecCard>
    ))}
  </SpecGrid>
);
