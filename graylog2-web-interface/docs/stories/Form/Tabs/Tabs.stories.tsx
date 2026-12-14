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
import { useState } from 'react';
import { MemoryRouter } from 'react-router-dom';
import type { Meta, StoryObj } from '@storybook/react-webpack5';

import NavTabs from 'components/common/NavTabs';
import SectionTabs from 'components/common/SectionTabs';

const meta = {
  title: 'Components/Navigation/Tabs',
  component: NavTabs,
  parameters: {
    layout: 'padded',
  },
  decorators: [
    (Story) => (
      <MemoryRouter initialEntries={['/tab-1']}>
        <Story />
      </MemoryRouter>
    ),
  ],
  argTypes: {
    items: {
      control: 'object',
      description:
        'The tabs. Each tab links to its `path` and shows `description` as label. The tab whose path matches the current URL is active.',
      table: {
        type: {
          summary:
            'Array<{ description: string; path: string; exactPathMatch?: boolean; BadgeComponent?: React.ComponentType<{ text: string }> }>',
        },
      },
    },
  },
  args: {
    items: [
      { description: 'Tab 1', path: '/tab-1' },
      { description: 'Tab 2', path: '/tab-2' },
      { description: 'Tab 3', path: '/tab-3' },
    ],
  },
} satisfies Meta<typeof NavTabs>;

export default meta;
type Story = StoryObj<typeof meta>;

export const Default: Story = {};

const SECTIONS = [
  { value: 'details', title: 'Details' },
  { value: 'rules', title: 'Rules' },
  { value: 'outputs', title: 'Outputs' },
];

const SectionTabsExample = () => {
  const [section, setSection] = useState('details');

  return (
    <>
      <SectionTabs items={SECTIONS} value={section} onChange={setSection} aria-label="Stream sections" />
      <p role="tabpanel">Content of the {SECTIONS.find(({ value }) => value === section).title} section.</p>
    </>
  );
};

// Tabs that switch content without changing the URL, e.g. in an expanded table row.
export const WithoutURL: Story = {
  name: 'Section Tabs',
  render: () => <SectionTabsExample />,
  parameters: { controls: { disable: true } },
};
