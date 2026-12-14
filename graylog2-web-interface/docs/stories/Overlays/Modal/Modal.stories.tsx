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
import styled from 'styled-components';
import type { Meta, StoryObj } from '@storybook/react-webpack5';

import { Button, Input, Modal } from 'components/bootstrap';
import { ModalButtonToolbar, ModalSubmit } from 'components/common';

// Shows an open modal inside the story canvas instead of above the whole page. The transform makes the canvas the
// containing block of the modal's fixed overlay, so the overlay and the modal stay inside it.
const InlineStage = styled.div`
  position: relative;
  height: 380px;
  overflow: hidden;
  transform: translateZ(0);
`;

// Inline previews don't render in a portal, don't lock the page scroll and don't take the focus of the docs page.
// They are centered in the canvas, since Mantine's top offset is relative to the browser window.
const INLINE_ROOT_PROPS = {
  withinPortal: false,
  lockScroll: false,
  trapFocus: false,
  returnFocus: false,
  centered: true,
};

const noop = () => {};

const meta = {
  title: 'Components/Overlays/Modal',
  component: Modal,
  parameters: {
    layout: 'padded',
  },
  argTypes: {
    bsSize: {
      control: { type: 'select' },
      options: [undefined, 'small', 'large', 'xlarge'],
      description:
        'Width of the modal: `small` 440px, default 620px, `large` 780px, `xlarge` 1200px. The short forms `sm`, `lg` and `xl` work too.',
      table: { type: { summary: "'small' | 'large' | 'xlarge'" } },
    },
    closable: {
      control: { type: 'boolean' },
      description: 'Closes the modal with Esc.',
      table: { defaultValue: { summary: 'true' } },
    },
    backdrop: {
      control: { type: 'boolean' },
      description: 'Shows the dark overlay behind the modal.',
      table: { defaultValue: { summary: 'true' } },
    },
    scrollInContent: {
      control: false,
      description: 'Scrolls the body instead of the whole modal, so header and footer stay visible.',
      table: { defaultValue: { summary: 'false' } },
    },
    fullScreen: { control: false, table: { defaultValue: { summary: 'false' } } },
    isConfirmDialog: {
      control: false,
      description: 'Puts the modal above other modals, for confirmations opened from a modal.',
      table: { defaultValue: { summary: 'false' } },
    },
    show: { control: false, description: 'Opens the modal.' },
    onHide: { control: false, description: 'Called when the modal closes, by Esc, the close button or the overlay.' },
    rootProps: { table: { disable: true } },
    className: { table: { disable: true } },
    children: { table: { disable: true } },
  },
  args: { show: true, onHide: noop, children: null },
} satisfies Meta<typeof Modal>;

export default meta;
type Story = StoryObj<typeof meta>;

const inline: Story['decorators'] = [
  (Story) => (
    <InlineStage>
      <Story />
    </InlineStage>
  ),
];

/** A modal with a title, a short form and the submit buttons in the footer. */
export const Default: Story = {
  decorators: inline,
  render: (args) => (
    <Modal {...args} rootProps={INLINE_ROOT_PROPS}>
      <Modal.Header>
        <Modal.Title>Edit Stream</Modal.Title>
      </Modal.Header>
      <Modal.Body>
        <Input id="modal-stream-title" type="text" label="Title" defaultValue="Firewall logs" />
        <Input
          id="modal-stream-description"
          type="text"
          label="Description"
          defaultValue="Messages from the perimeter firewalls"
        />
      </Modal.Body>
      <Modal.Footer>
        <ModalSubmit submitButtonText="Update stream" onCancel={noop} onSubmit={noop} submitButtonType="button" />
      </Modal.Footer>
    </Modal>
  ),
};

/** Confirms a destructive action. The danger button goes on the right, with Cancel to its left. */
export const Confirmation: Story = {
  decorators: inline,
  args: { bsSize: 'small' },
  parameters: { controls: { disable: true } },
  render: (args) => (
    <Modal {...args} rootProps={INLINE_ROOT_PROPS}>
      <Modal.Header>
        <Modal.Title>Delete Index Set?</Modal.Title>
      </Modal.Header>
      <Modal.Body>This permanently removes the index set and every message stored in it.</Modal.Body>
      <Modal.Footer>
        <ModalButtonToolbar>
          <Button variant="outlined" onClick={noop}>
            Cancel
          </Button>
          <Button bsStyle="danger" onClick={noop}>
            Delete index set
          </Button>
        </ModalButtonToolbar>
      </Modal.Footer>
    </Modal>
  ),
};

const OpenFromButtonStory = () => {
  const [show, setShow] = useState(false);
  const close = () => setShow(false);

  return (
    <>
      <Button onClick={() => setShow(true)}>Edit stream</Button>
      <Modal show={show} onHide={close}>
        <Modal.Header>
          <Modal.Title>Edit Stream</Modal.Title>
        </Modal.Header>
        <Modal.Body>
          <Input id="modal-open-title" type="text" label="Title" defaultValue="Firewall logs" />
        </Modal.Body>
        <Modal.Footer>
          <ModalSubmit submitButtonText="Update stream" onCancel={close} onSubmit={close} submitButtonType="button" />
        </Modal.Footer>
      </Modal>
    </>
  );
};

/** In the product, a button opens the modal above the whole page. Click it to try focus, Esc and the overlay. */
export const OpenFromButton: Story = {
  name: 'Open from Button',
  parameters: { controls: { disable: true }, docs: { source: { type: 'dynamic' } } },
  render: () => <OpenFromButtonStory />,
};
