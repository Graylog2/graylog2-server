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
import React from 'react';
import styled, { css } from 'styled-components';

import { Icon } from 'components/common';
import type { IconName } from 'components/common/Icon/types';

import { StoryContainer, Token } from './shared';
import SpecGrid, { SpecCard, SpecPreview } from './SpecGrid';

type GroupIcon = {
  name: IconName;
  /** The state the icon stands for, e.g. "Closed". */
  state?: string;
};

type IconUsage = {
  title: string;
  icons: Array<GroupIcon>;
  description: string;
};

const DROPDOWN_EXPAND_COLLAPSE: Array<IconUsage> = [
  {
    title: 'Dropdown',
    icons: [{ name: 'arrow_drop_down' }],
    description:
      'Opens a menu or a list of options. Use it on every dropdown and menu trigger, never keyboard_arrow_down or a CSS caret.',
  },
  {
    title: 'Expand and Collapse',
    icons: [
      { name: 'keyboard_arrow_down', state: 'Collapsed' },
      { name: 'keyboard_arrow_up', state: 'Expanded' },
    ],
    description: 'Shows or hides content below the control, like a section, a table row or the rest of a list.',
  },
  {
    title: 'Expand and Collapse All',
    icons: [
      { name: 'expand_all', state: 'Collapsed' },
      { name: 'collapse_all', state: 'Expanded' },
    ],
    description: 'Expands or collapses every item of a list at once.',
  },
  {
    title: 'Disclosure',
    icons: [
      { name: 'chevron_right', state: 'Collapsed' },
      { name: 'keyboard_arrow_down', state: 'Expanded' },
    ],
    description:
      'Sits in front of a label and reveals the content that belongs to it, like optional fields or the nodes of a tree.',
  },
];

const CLOSE_DELETE: Array<IconUsage> = [
  {
    title: 'Close, Remove and Clear',
    icons: [{ name: 'close' }],
    description:
      'Closes or dismisses something that can come back, like a modal, an alert or a preview. Also takes an item out of a selection or a list without deleting it, like a filter or an attachment, and resets a search or clears a selection. Nothing is lost.',
  },
  {
    title: 'Delete',
    icons: [{ name: 'delete' }],
    description:
      'Deletes data, like a saved entity, a rule or a row of a form. Use the danger color in menus, and ask for confirmation when the data can’t be restored.',
  },
  {
    title: 'Cancel',
    icons: [{ name: 'cancel' }],
    description:
      'Closes or removes a small component, like the remove button of a Chip. Use close for everything else that closes, removes or clears.',
  },
  {
    title: 'Side Panel',
    icons: [
      { name: 'right_panel_open', state: 'Hidden' },
      { name: 'right_panel_close', state: 'Shown' },
    ],
    description: 'Opens or hides a side panel, like the right sidebar. Use left_panel_close for panels on the left.',
  },
];

const ADD_CREATE: Array<IconUsage> = [
  {
    title: 'Add and Create',
    icons: [{ name: 'add' }],
    description:
      'Creates something new or adds an item, like a new entity, a rule, a row of a form or a condition. Use it on create buttons and add buttons alike.',
  },
  {
    title: 'Add From a Library',
    icons: [{ name: 'assignment_add' }],
    description: 'Adds an existing item from a library instead of creating a new one, like a stored event procedure.',
  },
  {
    title: 'Add a Comment',
    icons: [{ name: 'add_comment' }],
    description: 'Adds a comment or starts a new conversation, like a notebook comment or a new assistant chat.',
  },
  {
    title: 'Add a Task',
    icons: [{ name: 'add_task' }],
    description: 'Adds an item to a list of open tasks, like an AI suggestion to the open items.',
  },
  {
    title: 'Add People',
    icons: [{ name: 'person_add' }],
    description: 'Shares an entity or gives users or teams access to it.',
  },
];

// The icons of a group always sit side by side, never wrapping.
const ALERTS_INFORMATION: Array<IconUsage> = [
  {
    title: 'Info and Success',
    icons: [
      { name: 'info', state: 'Info' },
      { name: 'check_circle', state: 'Success' },
    ],
    description: 'Alert sets these from its bsStyle: info for info and default alerts, check_circle for success.',
  },
  {
    title: 'Warning',
    icons: [{ name: 'warning' }],
    description:
      'Every warning message: warning alerts, and problems flagged next to a value, a table cell or an input.',
  },
  {
    title: 'Error and Danger',
    icons: [{ name: 'error' }],
    description: 'Errors and danger alerts, like a failed request or an action that can’t be undone.',
  },
  {
    title: 'Yes and No',
    icons: [
      { name: 'check_circle', state: 'Yes' },
      { name: 'cancel', state: 'No' },
    ],
    description: 'Shows whether something is active, enabled or synced, like the StatusIcon in a table cell.',
  },
  {
    title: 'Help',
    icons: [{ name: 'help' }],
    description: 'Opens a popover that explains a field or a value, like HoverForHelp and HelpPopoverButton.',
  },
  {
    title: 'Documentation',
    icons: [{ name: 'lightbulb_circle' }],
    description: 'Links to the Graylog documentation, like DocumentationLink.',
  },
  {
    title: 'Notifications',
    icons: [{ name: 'notifications' }],
    description: 'Stands for system notifications and event notifications.',
  },
];

const IconPair = styled.div(
  ({ theme }) => css`
    display: flex;
    flex-wrap: nowrap;
    align-items: flex-start;
    gap: ${theme.spacings.xl};
  `,
);

// Same spacing as the cards of All Icons: name, then the icon centered in a 48px high area, each a card gap apart.
const IconWithState = styled.div(
  ({ theme }) => css`
    display: flex;
    flex-direction: column;
    align-items: flex-start;
    gap: ${theme.spacings.sm};
    color: ${theme.colors.text.primary};
  `,
);

const State = styled.span(
  ({ theme }) => css`
    font-size: ${theme.fonts.size.small};
    color: ${theme.colors.text.secondary};
  `,
);

const UsageGrid = ({ usages, maxColumns = undefined }: { usages: Array<IconUsage>; maxColumns?: number }) => (
  <StoryContainer>
    <SpecGrid minColumnWidth={280} maxColumns={maxColumns}>
      {usages.map(({ title, icons, description }) => (
        <SpecCard
          key={title}
          label={title}
          preview={
            <IconPair>
              {icons.map(({ name, state }) => (
                <IconWithState key={name}>
                  <Token>{name}</Token>
                  <SpecPreview $centered $height={48}>
                    <Icon name={name} size="xl" />
                  </SpecPreview>
                  {state && <State>{state}</State>}
                </IconWithState>
              ))}
            </IconPair>
          }>
          {description}
        </SpecCard>
      ))}
    </SpecGrid>
  </StoryContainer>
);

export const DropdownExpandCollapseIconsDoc = () => <UsageGrid usages={DROPDOWN_EXPAND_COLLAPSE} maxColumns={2} />;

export const CloseDeleteIconsDoc = () => <UsageGrid usages={CLOSE_DELETE} />;

export const AddCreateIconsDoc = () => <UsageGrid usages={ADD_CREATE} />;

export const AlertsInformationIconsDoc = () => <UsageGrid usages={ALERTS_INFORMATION} />;
