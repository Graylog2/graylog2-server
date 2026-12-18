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

import SortableList from 'components/common/SortableList';
import { Button } from 'components/bootstrap';
import { Icon } from 'components/common';

type Field = { id: string; title: string };

const FIELDS: Array<Field> = [
  { id: 'timestamp', title: 'timestamp' },
  { id: 'source', title: 'source' },
  { id: 'message', title: 'message' },
  { id: 'http_status', title: 'http_status' },
];

const meta = {
  title: 'Components/Data Display/SortableList',
  component: SortableList,
  parameters: { layout: 'padded' },
  argTypes: {
    items: { control: false, description: 'The items, each with a unique `id` and a `title`.' },
    onMoveItem: { control: false, description: 'Called with the reordered list. Store it, the list keeps no state.' },
    disableDragging: { control: 'boolean', description: 'Hides the drag handles, e.g. while saving.' },
    alignItemContent: {
      control: { type: 'select' },
      options: ['flex-start', 'center'],
      description: 'Vertical alignment of the handle and the content.',
    },
    fullWidth: { control: 'boolean', description: 'Stretches the list to the width of its container.' },
    customContentRender: { control: false, description: 'Renders the content of an item, next to the handle.' },
    customListItemRender: {
      control: false,
      description: 'Renders the whole item. Place the given `dragHandle` yourself.',
    },
    displayOverlayInPortal: {
      control: false,
      description: "Renders the dragged item in a portal, so transformed containers like modals don't offset it.",
      table: { defaultValue: { summary: 'true' } },
    },
  },
  args: { disableDragging: false, fullWidth: true, onMoveItem: () => {} },
} satisfies Meta<typeof SortableList<Field>>;

export default meta;
type Story = StoryObj<typeof meta>;

/** The fields of a message table, in the order of its columns. */
export const Default: Story = {
  render: function Render(args) {
    const [items, setItems] = useState(FIELDS);

    return <SortableList {...args} items={items} onMoveItem={setItems} />;
  },
};

const RemovableItem = ({ title, onRemove }: { title: string; onRemove: () => void }) => (
  <div style={{ display: 'flex', flex: 1, justifyContent: 'space-between', alignItems: 'center' }}>
    {title}
    <Button bsSize="xs" onClick={onRemove} title={`Remove ${title}`}>
      <Icon size="xs" name="delete" />
    </Button>
  </div>
);

/** `customContentRender` adds a remove button to each item. */
export const WithActions: Story = {
  name: 'With actions',
  parameters: { controls: { disable: true } },
  render: function Render() {
    const [items, setItems] = useState(FIELDS);
    const remove = (id: string) => setItems((current) => current.filter((item) => item.id !== id));
    const renderContent = ({ item }: { item: Field }) => (
      <RemovableItem title={item.title} onRemove={() => remove(item.id)} />
    );

    return (
      <SortableList
        fullWidth
        alignItemContent="center"
        items={items}
        onMoveItem={setItems}
        customContentRender={renderContent}
      />
    );
  },
};
