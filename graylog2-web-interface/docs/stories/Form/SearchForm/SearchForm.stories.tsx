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
import type { Meta, StoryObj } from '@storybook/react-webpack5';

import SearchForm from 'components/common/SearchForm';

const STREAMS = ['Default stream', 'Firewall logs', 'Nginx access logs', 'Nginx error logs', 'Windows events'];

const meta = {
  title: 'Components/Inputs/SearchForm',
  component: SearchForm,
  parameters: { layout: 'padded' },
  argTypes: {
    placeholder: {
      control: 'text',
      description: 'Says what users search, e.g. "Search streams".',
      table: { defaultValue: { summary: "'Enter search query...'" } },
    },
    label: { control: 'text', description: 'Visible label before the input. Usually left out.' },
    onSearch: {
      control: false,
      description:
        'Called with the query 300ms after users stop typing, and with a function that ends the loading state.',
    },
    onReset: { control: false, description: 'Shows a button in the input that clears the search.' },
    onQueryChange: { control: false, description: 'Called with the query on every keystroke.' },
    query: { control: false, description: 'The initial query. A new value replaces what users typed.' },
    queryHelpComponent: { control: false, description: 'Help for the query syntax, shown in the input.' },
    useLoadingState: {
      control: 'boolean',
      description: 'Shows a spinner in the input until the search calls the function it gets.',
    },
    queryWidth: {
      control: 'number',
      description: 'Width of the input in pixels.',
      table: { defaultValue: { summary: '400' } },
    },
    focusAfterMount: { control: 'boolean', description: 'Focuses the input when the page opens.' },
    children: { control: false, description: 'Shown next to the input, e.g. a button.' },
    buttonLeftMargin: { table: { disable: true } },
    className: { table: { disable: true } },
    topMargin: { table: { disable: true } },
    wrapperClass: { table: { disable: true } },
  },
  args: { placeholder: 'Search streams', queryWidth: 400, useLoadingState: false, focusAfterMount: false },
} satisfies Meta<typeof SearchForm>;

export default meta;
type Story = StoryObj<typeof meta>;

/** Filters a list while users type. Clear it with the button in the input. */
export const Default: Story = {
  render: function Render(args) {
    const [query, setQuery] = useState('');
    const matches = STREAMS.filter((stream) => stream.toLowerCase().includes(query.toLowerCase()));

    return (
      <div>
        <SearchForm {...args} onSearch={setQuery} onReset={() => setQuery('')} />
        <ul>
          {matches.map((stream) => (
            <li key={stream}>{stream}</li>
          ))}
        </ul>
        {matches.length === 0 && <p>No streams have been found.</p>}
      </div>
    );
  },
};

/** With `useLoadingState`, a spinner shows while a slow search runs. */
export const Loading: Story = {
  parameters: { controls: { disable: true } },
  render: function Render() {
    const [query, setQuery] = useState('');
    const matches = STREAMS.filter((stream) => stream.toLowerCase().includes(query.toLowerCase()));
    const search = (newQuery: string, resetLoadingState: () => void) => {
      setTimeout(() => {
        setQuery(newQuery);
        resetLoadingState();
      }, 1000);
    };

    return (
      <div>
        <SearchForm placeholder="Search streams" useLoadingState onSearch={search} onReset={() => setQuery('')} />
        <ul>
          {matches.map((stream) => (
            <li key={stream}>{stream}</li>
          ))}
        </ul>
      </div>
    );
  },
};
