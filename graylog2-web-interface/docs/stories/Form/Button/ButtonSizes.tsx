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
import { BUTTON_HEIGHTS, BUTTON_ICON_SIZES } from 'components/bootstrap/Button';

import { Token } from '../../Foundation/shared';
import SpecGrid, { SpecCard, SpecPreview, SpecRow } from '../../Foundation/SpecGrid';

// The Sizes spec grid of the Button page, see Foundation/SpecGrid.tsx.

const SIZES = [
  { size: 'xs', name: 'Extra small', fontSize: '13.17', usage: 'Tables, cards, infographics, dense toolbars.' },
  { size: 'sm', name: 'Small', fontSize: '14.05', usage: 'Forms, modals, page headers, most interfaces.' },
  { size: 'md', name: 'Medium', fontSize: '16', usage: 'Empty states, prominent standalone actions.' },
] as const;

const formatPx = (value: string) => `${Math.round(parseFloat(value) * 100) / 100} px`;

const ButtonSizes = () => (
  <SpecGrid minColumnWidth={240}>
    {SIZES.map(({ size, name, fontSize, usage }) => (
      <SpecCard
        key={size}
        label={<Token>{`bsSize="${size}"`}</Token>}
        preview={
          <SpecPreview $centered $height={72}>
            <SpecRow>
              <Button bsSize={size} variant="light" leftIcon="add">
                {name}
              </Button>
              <Button bsSize={size} variant="outlined" rightIcon="arrow_drop_down">
                {name}
              </Button>
            </SpecRow>
          </SpecPreview>
        }
        title={`${formatPx(BUTTON_HEIGHTS[size])} high${size === 'sm' ? ' (default)' : ''}`}
        meta={`${fontSize} px text, ${BUTTON_ICON_SIZES[size]} px icons`}>
        {usage}
      </SpecCard>
    ))}
  </SpecGrid>
);

export default ButtonSizes;
