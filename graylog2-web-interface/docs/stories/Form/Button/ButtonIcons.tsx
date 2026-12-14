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

import { Button } from 'components/bootstrap';
import { Icon, IconButton } from 'components/common';

import { Table } from './ButtonHierarchy';
import { Verdict } from './ButtonPlacement';

import SpecGrid, { SpecCard, SpecPreview, SpecRow } from '../../Foundation/SpecGrid';

// The Icons spec grid of the Button page, see Foundation/SpecGrid.tsx.

const Preview = ({ children }: React.PropsWithChildren) => (
  <SpecPreview $centered $height={72}>
    <SpecRow>{children}</SpecRow>
  </SpecPreview>
);

/** Leading, trailing and icon-only buttons, and why not to put icons on both sides. */
const ButtonIcons = () => (
  <SpecGrid minColumnWidth={380}>
    <SpecCard
      preview={
        <Preview>
          <Button variant="light" leftIcon="download">
            Export
          </Button>
          <Button variant="outlined" leftIcon="content_copy">
            Copy ID
          </Button>
        </Preview>
      }
      title={<strong>Leading Icon</strong>}>
      Reinforces the action. Pick a familiar icon that matches the verb, and leave it out if no icon clearly fits.
    </SpecCard>
    <SpecCard
      preview={
        <Preview>
          <Button variant="light" rightIcon="arrow_drop_down">
            Actions
          </Button>
          <Button bsStyle="primary" variant="light" rightIcon="arrow_drop_down">
            Actions
          </Button>
        </Preview>
      }
      title={<strong>Trailing Icon</strong>}>
      Signals what happens next: a dropdown menu, a disclosure, or a direction. Don’t use a trailing icon as decoration.
    </SpecCard>
    <SpecCard
      preview={
        <Preview>
          <IconButton name="content_copy" title="Copy ID" variant="light" size="sm" />
        </Preview>
      }
      title={<strong>Icon-Only</strong>}>
      {'Use an '}
      <a href="./?path=/docs/components-buttons-iconbutton--docs" target="_top">
        IconButton
      </a>
      {' instead of a Button without a label.'}
    </SpecCard>
    <SpecCard
      preview={
        <Preview>
          <Button bsStyle="primary" leftIcon="check" rightIcon="arrow_forward">
            Button
          </Button>
        </Preview>
      }
      title={
        <Verdict $do={false}>
          <Icon name="close" /> Don’t
        </Verdict>
      }>
      Avoid icons on both sides unless the trailing icon opens a menu. Two decorative icons add noise without adding
      meaning.
    </SpecCard>
  </SpecGrid>
);

const PATTERNS = [
  {
    pattern: 'Text only',
    isDefault: true,
    useWhen: 'Primary actions, form submissions, and anything specific to the product',
    example: <Button bsStyle="primary">Create investigation</Button>,
  },
  {
    pattern: 'Icon + text',
    useWhen: 'Secondary or tertiary actions in toolbars and action bars, where icons help scanning',
    example: (
      <Button variant="light" leftIcon="download">
        Export
      </Button>
    ),
  },
  {
    pattern: 'Icon only',
    useWhen: 'Common actions in tight, frequently used spaces such as table rows and toolbars',
    example: <IconButton name="delete" title="Delete" variant="light" size="sm" />,
  },
];

/** When a button gets an icon: text only, icon and text, or icon only. */
export const ButtonIconPatterns = () => (
  <Table>
    <thead>
      <tr>
        <th>Pattern</th>
        <th>Use when</th>
        <th>Example</th>
      </tr>
    </thead>
    <tbody>
      {PATTERNS.map(({ pattern, isDefault, useWhen, example }) => (
        <tr key={pattern}>
          <td>
            <strong>{pattern}</strong>
            {isDefault && ' (default)'}
          </td>
          <td>{useWhen}</td>
          <td>{example}</td>
        </tr>
      ))}
    </tbody>
  </Table>
);

const DO_DONT = [
  {
    do: 'Use an icon-only button for common actions like copy, close, or delete in a table row',
    dont: 'Use an icon-only button for a product-specific action like “Reconcile”',
  },
  { do: 'Keep primary CTAs text-only', dont: 'Add a decorative icon to the primary button' },
  {
    do: 'Give every button in a toolbar the same treatment',
    dont: 'Mix buttons with and without icons in one group',
  },
];

/** Do and don't of icons in buttons. */
export const ButtonIconDoDont = () => (
  <Table>
    <thead>
      <tr>
        <th>
          <Verdict $do>
            <Icon name="check" /> Do
          </Verdict>
        </th>
        <th>
          <Verdict $do={false}>
            <Icon name="close" /> Don’t
          </Verdict>
        </th>
      </tr>
    </thead>
    <tbody>
      {DO_DONT.map((row) => (
        <tr key={row.do}>
          <td>{row.do}</td>
          <td>{row.dont}</td>
        </tr>
      ))}
    </tbody>
  </Table>
);

export default ButtonIcons;
