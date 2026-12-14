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

import { Button } from 'components/bootstrap';
import { BUTTON_VARIANTS } from 'components/bootstrap/buttonVariantColors';

const meta = {
  title: 'Components/Buttons/Button',
  component: Button,
  parameters: {
    layout: 'centered',
  },
  argTypes: {
    active: { table: { disable: true } },
    allowClickWhenDisabled: { table: { disable: true } },
    'aria-disabled': { table: { disable: true } },
    'aria-label': { table: { disable: true } },
    bsStyle: {
      control: { type: 'inline-radio' },
      options: ['default', 'primary', 'danger'],
      description: 'default (gray), primary (blue) or danger (red).',
      table: { type: { summary: "'default' | 'primary' | 'danger'" }, defaultValue: { summary: 'default' } },
    },
    variant: {
      control: { type: 'inline-radio' },
      options: BUTTON_VARIANTS,
      description: 'filled (default), light or outlined. Outlined buttons are gray or red.',
      table: { defaultValue: { summary: 'filled' } },
    },
    bsSize: {
      control: { type: 'inline-radio' },
      options: ['xs', 'sm', 'md'],
      table: { type: { summary: "'xs' | 'sm' | 'md'" }, defaultValue: { summary: 'sm' } },
    },
    leftIcon: { control: { type: 'text' } },
    rightIcon: { control: { type: 'text' } },
    className: { table: { disable: true } },
    'data-testid': { table: { disable: true } },
    form: { table: { disable: true } },
    href: { table: { disable: true } },
    id: { table: { disable: true } },
    name: { table: { disable: true } },
    onBlur: { table: { disable: true } },
    onFocus: { table: { disable: true } },
    onMouseEnter: { table: { disable: true } },
    onMouseLeave: { table: { disable: true } },
    onMouseMove: { table: { disable: true } },
    onPointerDown: { table: { disable: true } },
    onPointerEnter: { table: { disable: true } },
    rel: { table: { disable: true } },
    role: { table: { disable: true } },
    showOverflow: { table: { disable: true } },
    style: { table: { disable: true } },
    tabIndex: { table: { disable: true } },
    target: { table: { disable: true } },
    title: { table: { disable: true } },
    type: { table: { disable: true } },
  },
  args: { onClick: fn() },
} satisfies Meta<typeof Button>;

export default meta;
type Story = StoryObj<typeof meta>;

export const Primary: Story = {
  args: {
    children: 'Primary button',
    bsStyle: 'primary',
  },
};

const Grid = styled.div(
  ({ theme }) => css`
    display: grid;
    grid-template-columns: repeat(3, max-content);
    gap: ${theme.spacings.md} ${theme.spacings.xxl};
    align-items: center;
  `,
);

const ColumnTitle = styled.span(
  ({ theme }) => css`
    font-size: ${theme.fonts.size.small};
    color: ${theme.colors.text.secondary};
  `,
);

const ROWS = [
  { bsStyle: 'primary', variants: ['filled', 'light'] },
  { bsStyle: 'default', variants: ['filled', 'light', 'outlined'] },
  { bsStyle: 'danger', variants: ['filled', 'light', 'outlined'] },
  { bsStyle: 'default', disabled: true, variants: ['filled', 'light', 'outlined'] },
] as const;

/** Blue, gray and red buttons in the filled, light and outlined variants, and disabled. Outlined buttons are gray or red. */
export const Variants: Story = {
  parameters: { controls: { disable: true } },
  render: () => (
    <Grid>
      {BUTTON_VARIANTS.map((variant) => (
        <ColumnTitle key={variant}>{variant}</ColumnTitle>
      ))}
      {ROWS.map(({ bsStyle, variants, ...rest }) =>
        BUTTON_VARIANTS.map((variant) =>
          (variants as ReadonlyArray<string>).includes(variant) ? (
            <Button
              key={`${bsStyle}-${'disabled' in rest ? 'disabled' : 'enabled'}-${variant}`}
              bsStyle={bsStyle}
              variant={variant}
              disabled={'disabled' in rest}
              leftIcon="radio_button_unchecked"
              rightIcon="radio_button_unchecked">
              Button
            </Button>
          ) : (
            <span key={`${bsStyle}-${variant}`} />
          ),
        ),
      )}
    </Grid>
  ),
};
