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

import SourceCodeEditor from 'components/common/SourceCodeEditor';

const TEMPLATE = `--- [Event Definition] ---
Title:       \${event_definition_title}
Type:        \${event_definition_type}
--- [Event] ---
Timestamp:   \${event.timestamp}
Message:     \${event.message}
`;

const COLLECTOR_CONFIG = `filebeat.inputs:
  - type: filestream
    id: nginx
    paths:
      - /var/log/nginx/*.log
output.logstash:
  hosts: ["graylog.example.org:5044"]
`;

const meta = {
  title: 'Components/Inputs/SourceCodeEditor',
  component: SourceCodeEditor,
  parameters: { layout: 'padded' },
  argTypes: {
    id: { control: false, description: 'Unique id of the editor.' },
    mode: {
      control: { type: 'select' },
      options: ['text', 'json', 'yaml', 'markdown', 'lua'],
      description:
        'Syntax highlighting. "pipeline" (not in this list) highlights pipeline rules and loads the rule functions from the server.',
    },
    value: { control: false, description: 'The code. Control it: store it in `onChange` and pass it back.' },
    onChange: { control: false, description: 'Called with the new code on every change.' },
    height: { control: 'number', description: 'Height in pixels. Users can resize it, down to 200px.' },
    toolbar: { control: 'boolean', description: 'Shows the copy, paste, undo and redo buttons.' },
    readOnly: { control: 'boolean', description: 'Shows the code without letting users change it.' },
    resizable: { control: 'boolean', description: 'Shows the resize handle in the bottom right corner.' },
    wrapEnabled: { control: 'boolean', description: 'Wraps long lines instead of scrolling sideways.' },
    annotations: { control: false, description: 'Errors and warnings shown next to their line.' },
    focus: { table: { disable: true } },
    fontSize: { table: { disable: true } },
    innerRef: { table: { disable: true } },
    onBlur: { table: { disable: true } },
    onLoad: { table: { disable: true } },
    width: { table: { disable: true } },
  },
  args: {
    id: 'source-code-editor-default',
    mode: 'text',
    height: 200,
    toolbar: true,
    readOnly: false,
    resizable: true,
    wrapEnabled: false,
  },
} satisfies Meta<typeof SourceCodeEditor>;

export default meta;
type Story = StoryObj<typeof meta>;

/** The body template of an email notification. */
export const Default: Story = {
  render: function Render(args) {
    const [code, setCode] = useState(TEMPLATE);

    return <SourceCodeEditor {...args} value={code} onChange={setCode} />;
  },
};

/** A notification template with an unknown placeholder marked on its line. */
export const WithAnnotations: Story = {
  name: 'With annotations',
  parameters: { controls: { disable: true } },
  render: function Render() {
    const [code, setCode] = useState(TEMPLATE.replace('event.message', 'event.mesage'));

    return (
      <SourceCodeEditor
        id="source-code-editor-annotations"
        mode="text"
        value={code}
        onChange={setCode}
        annotations={[{ row: 5, column: 0, type: 'error', text: 'Unknown placeholder "event.mesage".' }]}
      />
    );
  },
};

/** Read-only, without the toolbar. */
export const ReadOnly: Story = {
  name: 'Read-only',
  parameters: { controls: { disable: true } },
  render: () => (
    <SourceCodeEditor
      id="source-code-editor-read-only"
      mode="yaml"
      value={COLLECTOR_CONFIG}
      readOnly
      toolbar={false}
      height={200}
    />
  ),
};
