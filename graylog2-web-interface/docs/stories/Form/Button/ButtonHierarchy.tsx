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

import { Button } from 'components/bootstrap';
import { ExternalLink } from 'components/common';

import { dataTableColors } from '../../Foundation/lumaTokens';
import { Token } from '../../Foundation/shared';
import SpecGrid, { SpecCard, SpecPreview, SpecRow } from '../../Foundation/SpecGrid';

const LEVELS = [
  {
    title: 'Primary',
    button: <Button bsStyle="primary">Create stream</Button>,
    description: 'The most important action on a surface. Use at most one per view, modal, or distinct section.',
    examples: 'Save changes, Create stream, Run search',
  },
  {
    title: 'Secondary',
    button: (
      <Button variant="light" leftIcon="download">
        Export
      </Button>
    ),
    description:
      'Supporting actions that matter but shouldn’t compete with the primary, such as “Cancel” next to “Save,” or “Export” in a toolbar.',
    examples: 'Cancel, Export, Add filter',
  },
  {
    title: 'Tertiary',
    button: <Button variant="outlined">Reset filters</Button>,
    description:
      'Low-emphasis actions, often in dense layouts or alongside other buttons, where a filled style would add visual noise.',
    examples: 'Reset filters, Show details, Copy ID',
  },
];

const ButtonHierarchy = () => (
  <SpecGrid>
    {LEVELS.map(({ title, button, description, examples }) => (
      <SpecCard
        key={title}
        preview={
          <SpecPreview $centered $height={96}>
            {button}
          </SpecPreview>
        }
        title={<strong>{title}</strong>}
        footer={`Examples: ${examples}`}>
        {description}
      </SpecCard>
    ))}
  </SpecGrid>
);

const INTENTS = [
  {
    title: 'Destructive',
    button: <Button bsStyle="danger">Delete stream</Button>,
    description:
      'For actions that delete data or can’t easily be undone. Always follow with a confirmation dialog or offer undo, and name the consequence in the label.',
    examples: 'Delete stream, Remove user, Purge index',
  },
  {
    title: 'Destructive Secondary',
    button: (
      <Button bsStyle="danger" variant="light" leftIcon="delete">
        Remove
      </Button>
    ),
    description:
      'A quieter destructive style for repeated or lower-risk actions, such as removing an item from a list, where a solid red button on every row would overwhelm the page.',
    examples: 'Remove, Detach rule, Clear selection',
  },
];

/** Destructive intent at primary (filled) and secondary (light) emphasis. */
export const ButtonIntent = () => (
  <SpecGrid minColumnWidth={260}>
    {INTENTS.map(({ title, button, description, examples }) => (
      <SpecCard
        key={title}
        preview={
          <SpecPreview $centered $height={96}>
            {button}
          </SpecPreview>
        }
        title={<strong>{title}</strong>}
        footer={`Examples: ${examples}`}>
        {description}
      </SpecCard>
    ))}
  </SpecGrid>
);

/** When to use a button and when to use a link. */
export const ButtonOrLink = () => (
  <SpecGrid minColumnWidth={260}>
    <SpecCard
      preview={
        <SpecPreview $centered $height={96}>
          <SpecRow>
            <Button variant="light">Add filter</Button>
            <Button bsStyle="primary">Save changes</Button>
          </SpecRow>
        </SpecPreview>
      }
      title={<strong>Use a Button</strong>}
      footer={
        <>
          Rendered as <Token>{'<Button>'}</Token>
        </>
      }>
      When the action changes something: submits data, opens a modal or menu, toggles a setting, or deletes.
    </SpecCard>
    <SpecCard
      preview={
        <SpecPreview $centered $height={96}>
          <ExternalLink href="https://go2docs.graylog.org/current/making_sense_of_your_log_data/pipelines.html">
            Read the pipeline docs
          </ExternalLink>
        </SpecPreview>
      }
      title={<strong>Use a Link</strong>}
      footer={
        <>
          Rendered as <Token>{'<a href>'}</Token>
        </>
      }>
      If the destination is known before the click and nothing else happens, use a link. If the click does something and
      navigation follows, use a button.
    </SpecCard>
  </SpecGrid>
);

const EXAMPLES = [
  { example: 'Streams (main nav)', use: 'Link', why: 'Known destination' },
  { example: 'View stream details', use: 'Link', why: 'Known destination' },
  { example: 'Read the docs', use: 'Link', why: 'External destination' },
  { example: 'Save changes', use: 'Button', why: 'Action, then redirect' },
  { example: 'Open settings modal', use: 'Button', why: 'Stays on the page' },
  { example: 'System (nav dropdown)', use: 'Button', why: 'Opens a menu' },
  { example: 'Export results', use: 'Button', why: 'Generates a file on click' },
  { example: 'Download content pack', use: 'Link', why: 'File already exists' },
];

// Same frame as the spec grid: bordered, rounded, with a filled header row and striped rows, in the DataTable colors.
// Also used by ButtonIcons.
export const Table = styled.table(
  ({ theme }) => css`
    width: 100%;
    margin: ${theme.spacings.md} 0 ${theme.spacings.xl};
    border-collapse: separate;
    border-spacing: 0;
    border: 1px solid ${theme.colors.table.row.divider};
    border-radius: var(--mantine-radius-md);
    overflow: hidden;

    th,
    td {
      padding: ${theme.spacings.sm} ${theme.spacings.md};
      text-align: left;
      border-bottom: 1px solid;
    }

    th {
      font-weight: normal;
    }

    ${dataTableColors(theme)}

    tbody tr:nth-of-type(even) {
      background-color: ${theme.colors.table.row.backgroundStriped};
    }

    tr:last-child td {
      border-bottom: none;
    }
  `,
);

/** Examples of actions and whether they use a button or a link. */
export const ButtonOrLinkExamples = () => (
  <Table>
    <thead>
      <tr>
        <th>Example</th>
        <th>Use</th>
        <th>Why</th>
      </tr>
    </thead>
    <tbody>
      {EXAMPLES.map(({ example, use, why }) => (
        <tr key={example}>
          <td>{example}</td>
          <td>{use}</td>
          <td>{why}</td>
        </tr>
      ))}
    </tbody>
  </Table>
);

export default ButtonHierarchy;
