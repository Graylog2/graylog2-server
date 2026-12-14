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
import { BUTTON_HEIGHTS, BUTTON_ICON_SIZES } from 'components/bootstrap/Button';

import { Token } from '../../Foundation/shared';
import SpecGrid, { SpecCard, SpecPreview, SpecRow } from '../../Foundation/SpecGrid';

// The Sizes spec grid of the IconButton page, see Foundation/SpecGrid.tsx. The sizes match the Button sizes.

const SIZES = [
  { size: 'xs', name: 'Extra small', usage: 'Tables, cards, infographics, dense toolbars.' },
  { size: 'sm', name: 'Small', usage: 'Forms, modals, page headers, most interfaces.' },
  { size: 'md', name: 'Medium', usage: 'Empty states, prominent standalone actions.' },
] as const;

const formatPx = (value: string) => `${Math.round(parseFloat(value) * 100) / 100} px`;

const IconButtonSizes = () => (
  <SpecGrid minColumnWidth={240}>
    {SIZES.map(({ size, name, usage }) => (
      <SpecCard
        key={size}
        label={<Token>{`size="${size}"`}</Token>}
        preview={
          <SpecPreview $centered $height={72}>
            <SpecRow>
              <IconButton name="add" title={`${name} primary`} bsStyle="primary" variant="filled" size={size} />
              <IconButton name="arrow_back" title={`${name} light`} variant="light" size={size} />
              <IconButton name="more_horiz" title={`${name} outlined`} variant="outlined" size={size} />
              <IconButton name="close" title={`${name} subtle`} variant="subtle" size={size} />
            </SpecRow>
          </SpecPreview>
        }
        title={`${formatPx(BUTTON_HEIGHTS[size])} × ${formatPx(BUTTON_HEIGHTS[size])}`}
        meta={`${BUTTON_ICON_SIZES[size]} px icon`}>
        {usage}
      </SpecCard>
    ))}
  </SpecGrid>
);

export default IconButtonSizes;
