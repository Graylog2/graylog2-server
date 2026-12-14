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

import { Button, Input } from 'components/bootstrap';
import ConfirmDialog from 'components/common/ConfirmDialog';

const noop = () => {};

const meta = {
  title: 'Components/Overlays/ConfirmDialog',
  component: ConfirmDialog,
  parameters: {
    layout: 'padded',
    controls: { disable: true },
    docs: { source: { type: 'dynamic' } },
  },
  argTypes: {
    title: { description: 'The question the dialog asks, e.g. "Delete Stream?".' },
    children: { description: 'Explains what happens when users confirm.' },
    show: { description: 'Opens the dialog.', table: { defaultValue: { summary: 'false' } } },
    onConfirm: {
      description:
        'Called by the confirm button. With `hideCancelButton`, Esc, the close button and the overlay call it too.',
    },
    onCancel: { description: 'Called by Cancel, Esc, the close button and the overlay.' },
    btnConfirmText: {
      description: 'Label of the confirm button. Name the action, e.g. "Delete stream".',
      table: { defaultValue: { summary: 'Confirm' } },
    },
    btnConfirmStyle: {
      description: 'Style of the confirm button. Use `danger` for destructive actions, e.g. deleting an entity.',
      table: { type: { summary: "'primary' | 'danger'" }, defaultValue: { summary: 'primary' } },
    },
    btnConfirmDisabled: {
      description: 'Disables the confirm button, e.g. until users checked a confirmation checkbox.',
      table: { defaultValue: { summary: 'false' } },
    },
    hideCancelButton: {
      description: 'Shows only the confirm button, for messages users acknowledge.',
      table: { defaultValue: { summary: 'false' } },
    },
    isAsyncSubmit: {
      description: 'Shows a spinner in the confirm button while `isSubmitting` is true. Needs `submitLoadingText`.',
      table: { defaultValue: { summary: 'false' } },
    },
    isSubmitting: { description: 'Whether the confirmed action is still running. Disables both buttons.' },
    submitLoadingText: { description: 'Label of the confirm button while submitting, e.g. "Deleting stream...".' },
  },
  args: { show: false, title: '', children: null, onConfirm: noop },
} satisfies Meta<typeof ConfirmDialog>;

export default meta;
type Story = StoryObj<typeof meta>;

const DefaultStory = () => {
  const [show, setShow] = useState(false);
  const close = () => setShow(false);

  return (
    <>
      <Button onClick={() => setShow(true)}>Delete stream</Button>
      <ConfirmDialog
        show={show}
        title="Delete Stream?"
        btnConfirmText="Delete stream"
        btnConfirmStyle="danger"
        onCancel={close}
        onConfirm={close}>
        This permanently deletes the stream &quot;Firewall events&quot;. Its messages stay in their index set.
      </ConfirmDialog>
    </>
  );
};

/** Asks users to confirm an action. Click the button to open the dialog. */
export const Default: Story = {
  render: () => <DefaultStory />,
};

const SUBMIT_DURATION = 1500;

const AsyncSubmitStory = () => {
  const [show, setShow] = useState(false);
  const [isSubmitting, setIsSubmitting] = useState(false);

  const confirm = () => {
    setIsSubmitting(true);

    setTimeout(() => {
      setIsSubmitting(false);
      setShow(false);
    }, SUBMIT_DURATION);
  };

  return (
    <>
      <Button onClick={() => setShow(true)}>Restart Data Nodes</Button>
      <ConfirmDialog
        show={show}
        title="Restart Data Nodes?"
        btnConfirmText="Restart Data Nodes"
        isAsyncSubmit
        isSubmitting={isSubmitting}
        submitLoadingText="Restarting Data Nodes..."
        onCancel={() => setShow(false)}
        onConfirm={confirm}>
        Searches are slower while the Data Nodes restart. This takes a few minutes.
      </ConfirmDialog>
    </>
  );
};

/** Keeps the dialog open while the action runs, with a spinner in the confirm button. */
export const AsyncSubmit: Story = {
  name: 'Async Submit',
  render: () => <AsyncSubmitStory />,
};

const DisabledConfirmStory = () => {
  const [show, setShow] = useState(false);
  const [understood, setUnderstood] = useState(false);

  const close = () => {
    setShow(false);
    setUnderstood(false);
  };

  return (
    <>
      <Button onClick={() => setShow(true)}>Reset migration</Button>
      <ConfirmDialog
        show={show}
        title="Reset Migration?"
        btnConfirmText="Reset migration"
        btnConfirmStyle="danger"
        btnConfirmDisabled={!understood}
        onCancel={close}
        onConfirm={close}>
        <p>This discards the progress of the migration. You have to start it again from the first step.</p>
        <Input
          id="confirm-dialog-understood"
          type="checkbox"
          label="I understand that the progress is lost"
          checked={understood}
          onChange={(event: React.ChangeEvent<HTMLInputElement>) => setUnderstood(event.target.checked)}
        />
      </ConfirmDialog>
    </>
  );
};

/** For actions with severe consequences, the confirm button stays disabled until users checked a checkbox. */
export const DisabledConfirm: Story = {
  name: 'Disabled Confirm',
  render: () => <DisabledConfirmStory />,
};

const WithoutCancelStory = () => {
  const [show, setShow] = useState(false);
  const close = () => setShow(false);

  return (
    <>
      <Button onClick={() => setShow(true)}>Finish upgrade</Button>
      <ConfirmDialog show={show} title="Upgrade Finished" btnConfirmText="Continue" hideCancelButton onConfirm={close}>
        All Data Nodes run the new OpenSearch version.
      </ConfirmDialog>
    </>
  );
};

/** Shows only the confirm button, for a message users acknowledge. */
export const WithoutCancel: Story = {
  name: 'Without Cancel',
  render: () => <WithoutCancelStory />,
};
