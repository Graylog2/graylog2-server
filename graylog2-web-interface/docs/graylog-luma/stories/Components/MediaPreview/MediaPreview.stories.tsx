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

import MediaPreview from 'components/common/MediaPreview';

const Diagram = ({ width }: { width: number }) => (
  <svg width={width} viewBox="0 0 300 80" role="img" aria-label="Example diagram">
    <rect x="1" y="20" width="90" height="40" rx="4" fill="none" stroke="currentColor" />
    <text x="46" y="45" textAnchor="middle" fill="currentColor">
      Input
    </text>
    <line x1="91" y1="40" x2="209" y2="40" stroke="currentColor" />
    <rect x="209" y="20" width="90" height="40" rx="4" fill="none" stroke="currentColor" />
    <text x="254" y="45" textAnchor="middle" fill="currentColor">
      Stream
    </text>
  </svg>
);

const meta = {
  title: 'Components/MediaPreview',
  component: MediaPreview,
  parameters: {
    layout: 'centered',
    docs: {
      description: {
        component: [
          'Shows images and diagrams that are displayed small, e.g. in a sidebar, enlarged in an overlay on click.',
          'It closes with Escape, a click on the backdrop or the close button. It zooms up to 400% with its toolbar, the keys `+`, `-` and `0`, ctrl/cmd + wheel or pinching, and double-clicks (with Shift to zoom out). Dragging and the arrow keys move zoomed content; on diagram labels, dragging and double-clicking select text.',
          '',
          '- `title` names the content for screen readers ("Enlarge {title}").',
          '- `preview` replaces the content in the overlay, e.g. to give a diagram a larger size.',
          '- Markdown uses it for Mermaid diagrams and images.',
          '',
          'There is no approved design for it yet.',
        ].join('\n'),
      },
    },
  },
  tags: ['autodocs'],
  argTypes: {
    children: { table: { disable: true } },
    className: { table: { disable: true } },
    preview: { table: { disable: true } },
  },
} satisfies Meta<typeof MediaPreview>;

export default meta;
type Story = StoryObj<typeof meta>;

export const Default: Story = {
  args: {
    title: 'diagram',
    children: <Diagram width={150} />,
    preview: <Diagram width={600} />,
  },
};
