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
import styled, { css } from 'styled-components';
import type { Meta, StoryObj } from '@storybook/react-webpack5';
import { fn } from 'storybook/test';

import { IconButton } from 'components/common';
import { ICON_BUTTON_VARIANTS } from 'components/bootstrap/buttonVariantColors';

const meta = {
  title: 'Components/Buttons/IconButton',
  component: IconButton,
  parameters: {
    layout: 'centered',
  },
  argTypes: {
    name: { control: { type: 'text' }, description: 'Name of the Material Symbol, see Foundation → Icons.' },
    title: {
      control: { type: 'text' },
      description: 'Says what the button does. Shown as tooltip and used as accessible name.',
    },
    bsStyle: {
      control: { type: 'inline-radio' },
      options: ['default', 'primary', 'danger'],
      description: 'default (gray), primary (blue) or danger (red).',
      table: { type: { summary: "'default' | 'primary' | 'danger'" }, defaultValue: { summary: 'default' } },
    },
    variant: {
      control: { type: 'inline-radio' },
      options: ICON_BUTTON_VARIANTS,
      description: 'filled, light, outlined or subtle. Primary (blue) icon buttons are only filled or light.',
      table: { type: { summary: "'filled' | 'light' | 'outlined' | 'subtle'" } },
    },
    size: {
      control: { type: 'inline-radio' },
      options: ['xs', 'sm', 'md'],
      table: { type: { summary: "'xs' | 'sm' | 'md'" }, defaultValue: { summary: 'xs' } },
    },
    disabled: { control: { type: 'boolean' } },
    allowClickWhenDisabled: { table: { disable: true } },
    ariaLabel: { table: { disable: true } },
    className: { table: { disable: true } },
    'data-testid': { table: { disable: true } },
    focusable: { table: { disable: true } },
    href: { table: { disable: true } },
    iconSize: { table: { disable: true } },
    iconType: { table: { disable: true } },
    rel: { table: { disable: true } },
    rotation: { table: { disable: true } },
    showTitle: { table: { disable: true } },
    showTooltip: { table: { disable: true } },
    target: { table: { disable: true } },
  },
  args: { name: 'arrow_back', title: 'Back', variant: 'light', size: 'sm', onClick: fn() },
} satisfies Meta<typeof IconButton>;

export default meta;
type Story = StoryObj<typeof meta>;

export const Default: Story = {};

const Grid = styled.div(
  ({ theme }) => css`
    display: grid;
    grid-template-columns: repeat(4, max-content);
    gap: ${theme.spacings.md} ${theme.spacings.xxl};
    align-items: center;
    justify-items: center;
  `,
);

const ColumnTitle = styled.span(
  ({ theme }) => css`
    font-size: ${theme.fonts.size.small};
    color: ${theme.colors.text.secondary};
  `,
);

// Blue icon buttons don't have the outlined and subtle variants.
const ROWS = [
  { bsStyle: 'primary', variants: ['filled', 'light'] },
  { bsStyle: 'default', variants: ICON_BUTTON_VARIANTS },
  { bsStyle: 'danger', variants: ICON_BUTTON_VARIANTS },
  { bsStyle: 'default', disabled: true, variants: ICON_BUTTON_VARIANTS },
] as const;

/** Blue, gray and red icon buttons in the filled, light, outlined and subtle variants, and disabled. */
export const Variants: Story = {
  parameters: { controls: { disable: true } },
  render: () => (
    <Grid>
      {ICON_BUTTON_VARIANTS.map((variant) => (
        <ColumnTitle key={variant}>{variant}</ColumnTitle>
      ))}
      {ROWS.map(({ bsStyle, variants, ...rest }) => {
        const disabled = 'disabled' in rest;

        return ICON_BUTTON_VARIANTS.map((variant) => {
          const key = `${bsStyle}-${disabled ? 'disabled' : 'enabled'}-${variant}`;

          return (variants as ReadonlyArray<string>).includes(variant) ? (
            <IconButton
              key={key}
              name="radio_button_unchecked"
              title={`${bsStyle} ${variant}`}
              bsStyle={bsStyle}
              variant={variant}
              size="sm"
              disabled={disabled}
            />
          ) : (
            <span key={key} />
          );
        });
      })}
    </Grid>
  ),
};
