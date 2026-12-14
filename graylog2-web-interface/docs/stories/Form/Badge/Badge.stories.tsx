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
import type { Meta, StoryObj } from '@storybook/react-webpack5';

import { Badge } from 'components/bootstrap';
import BetaBadge from 'components/common/BetaBadge';
import CountBadge from 'components/common/CountBadge';
import PreviewBadge from 'components/common/PreviewBadge';
import { BADGE_COLORS, BADGE_VARIANTS, BADGE_SIZES } from 'components/bootstrap/Badge';

import { BadgeColorsSpec, BadgeSizesSpec } from './BadgeSpecs';

// Badge is wrapped in forwardRef, so Storybook can't read its prop types. List them here for the props table.
const union = (values: ReadonlyArray<string>) => values.map((value) => `'${value}'`).join(' | ');

const MAX_COUNT = 99;
const formatCount = (count: number) => (count > MAX_COUNT ? `${MAX_COUNT}+` : String(count));

const meta = {
  title: 'Components/Data Display/Badge',
  component: Badge,
  parameters: {
    layout: 'centered',
  },
  argTypes: {
    children: { control: 'text', description: 'The badge text', table: { type: { summary: 'React.ReactNode' } } },
    color: {
      control: { type: 'select' },
      options: BADGE_COLORS,
      description: 'Semantic color: picks the background and text pair from the theme',
      table: { type: { summary: union(BADGE_COLORS) } },
    },
    variant: {
      control: { type: 'select' },
      options: BADGE_VARIANTS,
      description: '"filled" (solid background, the default) or "light" (tinted background)',
      table: { type: { summary: union(BADGE_VARIANTS) }, defaultValue: { summary: "'filled'" } },
    },
    size: {
      control: { type: 'select' },
      options: BADGE_SIZES,
      description: 'Badge size',
      table: { type: { summary: union(BADGE_SIZES) }, defaultValue: { summary: "'md'" } },
    },
    dot: {
      control: 'boolean',
      description: 'Shows a small dot before the text, for a live, actively changing state. Replaces leftIcon.',
      table: { type: { summary: 'boolean' }, defaultValue: { summary: 'false' } },
    },
    leftIcon: {
      control: 'text',
      description: 'Icon name shown before the text, e.g. "play_arrow"',
      table: { type: { summary: 'IconName' } },
    },
    rightIcon: {
      control: 'text',
      description: 'Icon name shown after the text, e.g. "pause"',
      table: { type: { summary: 'IconName' } },
    },
    'aria-label': {
      control: 'text',
      description: 'Accessible name, e.g. "3 unread notifications" for a count badge',
      table: { type: { summary: 'string' } },
    },
    // Badges are not interactive, so the click props are left out of the docs.
    onClick: { table: { disable: true } },
    onMouseEnter: { table: { disable: true } },
    onMouseLeave: { table: { disable: true } },
    bsSize: { table: { disable: true } },
    bsStyle: { table: { disable: true } },
    className: { table: { disable: true } },
    'data-testid': { table: { disable: true } },
    role: { table: { disable: true } },
    style: { table: { disable: true } },
    title: { table: { disable: true } },
    uppercase: { table: { disable: true } },
  },
} satisfies Meta<typeof Badge>;

export default meta;
type Story = StoryObj<typeof meta>;

export const Default: Story = {
  args: {
    children: 'Running',
    color: 'success',
    variant: 'filled',
  },
};

export const StatusColors: Story = {
  parameters: { controls: { disable: true }, layout: 'padded' },
  render: () => <BadgeColorsSpec />,
};

export const Sizes: Story = {
  parameters: { controls: { disable: true }, layout: 'padded' },
  render: () => <BadgeSizesSpec />,
};

export const Count: Story = {
  parameters: { controls: { disable: true } },
  render: () => (
    <div style={{ display: 'flex', gap: '24px', alignItems: 'center' }}>
      {[3, 42, 120].map((count) => (
        <span key={count} style={{ display: 'inline-flex', gap: '6px', alignItems: 'center' }}>
          Notifications
          <Badge color="danger" aria-label={`${count} unread notifications`}>
            {formatCount(count)}
          </Badge>
        </span>
      ))}
    </div>
  ),
};

const Row = ({ children }: React.PropsWithChildren) => (
  <div style={{ display: 'flex', gap: '24px', alignItems: 'center' }}>{children}</div>
);

/** `CountBadge` shows how many items a cell or a list holds, e.g. the users of a role. */
export const CountBadges: Story = {
  name: 'CountBadge',
  parameters: { controls: { disable: true } },
  render: () => (
    <Row>
      <span>
        <CountBadge count={3} /> admin, editor, viewer
      </span>
      <CountBadge count={4134340} abbreviate title="4,134,340 messages" />
      <CountBadge count={12} iconName="warning" title="12 failures" />
    </Row>
  ),
};

/** `BetaBadge` and `PreviewBadge` mark features that are not generally available yet. */
export const Lifecycle: Story = {
  name: 'BetaBadge and PreviewBadge',
  parameters: { controls: { disable: true } },
  render: () => (
    <Row>
      <h2 style={{ margin: 0 }}>
        Collectors Overview <PreviewBadge />
      </h2>
      <h2 style={{ margin: 0 }}>
        Anomaly Detection <BetaBadge />
      </h2>
    </Row>
  ),
};
