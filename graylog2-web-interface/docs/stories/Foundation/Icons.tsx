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

// ─── Icons ─────────────────────────────────────────────────────────────────
// The icons used on the graylog-luma pages so far. Add an icon here when a page starts using it.
// Icons are Material Symbols Rounded, rendered by the Icon component (src/components/common/Icon).

// Keep the list in alphabetical order. `fill` is the value of the FILL axis: 0 is outlined, 1 is filled.
// An icon used in both styles gets one entry per fill.
const ICONS: Array<{ name: IconName; fill: 0 | 1 }> = [
  { name: 'account_circle', fill: 0 },
  { name: 'account_circle', fill: 1 },
  { name: 'add', fill: 0 },
  { name: 'add_chart', fill: 0 },
  { name: 'add_link', fill: 0 },
  { name: 'analytics', fill: 0 },
  { name: 'apps', fill: 0 },
  { name: 'archive', fill: 0 },
  { name: 'arrow_back', fill: 0 },
  { name: 'arrow_downward', fill: 0 },
  { name: 'arrow_drop_down', fill: 0 },
  { name: 'arrow_forward', fill: 0 },
  { name: 'arrow_menu_close', fill: 0 },
  { name: 'arrow_menu_open', fill: 0 },
  { name: 'arrow_or_edge', fill: 0 },
  { name: 'arrow_upward', fill: 0 },
  { name: 'article', fill: 0 },
  { name: 'assignment', fill: 0 },
  { name: 'assignment_add', fill: 0 },
  { name: 'browse_activity', fill: 0 },
  { name: 'cancel', fill: 1 },
  { name: 'check', fill: 0 },
  { name: 'check_circle', fill: 0 },
  { name: 'chevron_left', fill: 0 },
  { name: 'chevron_right', fill: 0 },
  { name: 'chip_extraction', fill: 0 },
  { name: 'close', fill: 0 },
  { name: 'close_fullscreen', fill: 0 },
  { name: 'comment', fill: 0 },
  { name: 'computer', fill: 0 },
  { name: 'content_copy', fill: 0 },
  { name: 'content_paste', fill: 0 },
  { name: 'content_paste_search', fill: 0 },
  { name: 'contract_delete', fill: 0 },
  { name: 'control_camera', fill: 0 },
  { name: 'corporate_fare', fill: 0 },
  { name: 'dark_mode', fill: 0 },
  { name: 'dashboard_customize', fill: 0 },
  { name: 'data_array', fill: 0 },
  { name: 'data_table', fill: 0 },
  { name: 'database', fill: 0 },
  { name: 'dataset', fill: 0 },
  { name: 'date_range', fill: 0 },
  { name: 'delete', fill: 0 },
  { name: 'description', fill: 0 },
  { name: 'directory_sync', fill: 0 },
  { name: 'download', fill: 0 },
  { name: 'drag_indicator', fill: 0 },
  { name: 'edit', fill: 0 },
  { name: 'edit_document', fill: 0 },
  { name: 'edit_square', fill: 0 },
  { name: 'error', fill: 0 },
  { name: 'event_busy', fill: 0 },
  { name: 'filter_list', fill: 0 },
  { name: 'find_in_page', fill: 0 },
  { name: 'find_in_page', fill: 1 },
  { name: 'folder', fill: 0 },
  { name: 'format_paragraph', fill: 0 },
  { name: 'forward', fill: 0 },
  { name: 'fullscreen', fill: 0 },
  { name: 'fullscreen_exit', fill: 0 },
  { name: 'gpp_bad', fill: 1 },
  { name: 'gpp_maybe', fill: 1 },
  { name: 'grid_view', fill: 1 },
  { name: 'group', fill: 0 },
  { name: 'group', fill: 1 },
  { name: 'help', fill: 0 },
  { name: 'hide_source', fill: 0 },
  { name: 'history', fill: 0 },
  { name: 'home', fill: 0 },
  { name: 'info', fill: 0 },
  { name: 'info_i', fill: 0 },
  { name: 'keyboard_arrow_down', fill: 0 },
  { name: 'keyboard_arrow_up', fill: 0 },
  { name: 'keyboard_tab', fill: 0 },
  { name: 'keyboard_tab_rtl', fill: 0 },
  { name: 'left_panel_close', fill: 0 },
  { name: 'left_panel_open', fill: 0 },
  { name: 'light_mode', fill: 0 },
  { name: 'lightbulb_circle', fill: 0 },
  { name: 'link', fill: 0 },
  { name: 'list_alt', fill: 0 },
  { name: 'list_alt_add', fill: 0 },
  { name: 'logout', fill: 0 },
  { name: 'mail', fill: 0 },
  { name: 'manage_search', fill: 0 },
  { name: 'more_horiz', fill: 0 },
  { name: 'move_group', fill: 0 },
  { name: 'network_node', fill: 0 },
  { name: 'note_add', fill: 0 },
  { name: 'note_alt', fill: 0 },
  { name: 'notification_add', fill: 0 },
  { name: 'notifications', fill: 0 },
  { name: 'open_in_full', fill: 0 },
  { name: 'open_in_new', fill: 0 },
  { name: 'page_info', fill: 0 },
  { name: 'pause', fill: 0 },
  { name: 'person', fill: 0 },
  { name: 'person_add', fill: 0 },
  { name: 'pinboard', fill: 0 },
  { name: 'play_arrow', fill: 1 },
  { name: 'priority_high', fill: 0 },
  { name: 'radio_button_unchecked', fill: 0 },
  { name: 'redo', fill: 0 },
  { name: 'reopen_window', fill: 0 },
  { name: 'reply', fill: 0 },
  { name: 'save', fill: 0 },
  { name: 'save_as', fill: 0 },
  { name: 'scan_delete', fill: 0 },
  { name: 'schedule', fill: 0 },
  { name: 'schedule', fill: 1 },
  { name: 'search', fill: 0 },
  { name: 'send', fill: 0 },
  { name: 'settings', fill: 0 },
  { name: 'shield', fill: 0 },
  { name: 'sort', fill: 0 },
  { name: 'star', fill: 0 },
  { name: 'storage', fill: 1 },
  { name: 'subscript', fill: 0 },
  { name: 'surgical', fill: 0 },
  { name: 'swap_vert', fill: 0 },
  { name: 'switch_access', fill: 1 },
  { name: 'sync', fill: 0 },
  { name: 'table', fill: 0 },
  { name: 'team_dashboard', fill: 0 },
  { name: 'top_panel_close', fill: 0 },
  { name: 'top_panel_open', fill: 0 },
  { name: 'trending_down', fill: 0 },
  { name: 'trending_up', fill: 0 },
  { name: 'troubleshoot', fill: 0 },
  { name: 'undo', fill: 0 },
  { name: 'unfold_more', fill: 0 },
  { name: 'update', fill: 0 },
  { name: 'variable_add', fill: 0 },
  { name: 'view_column', fill: 0 },
  { name: 'view_list', fill: 1 },
  { name: 'visibility', fill: 0 },
  { name: 'visibility_off', fill: 0 },
  { name: 'widgets', fill: 0 },
  { name: 'width_normal', fill: 0 },
  { name: 'youtube_searched_for', fill: 0 },
  { name: 'zoom_in', fill: 0 },
  { name: 'zoom_out_map', fill: 0 },
];

// Icon sizes of the design system. 1rem is 16px.
const ICON_SIZES: Array<{ size: string; rem: number }> = [
  { size: 'xs', rem: 0.875 },
  { size: 'sm', rem: 1 },
  { size: 'md', rem: 1.125 },
  { size: 'lg', rem: 1.25 },
  { size: 'xl', rem: 1.5 },
];

const IconSample = styled(Icon)(
  ({ theme }) => css`
    font-size: 24px;
    color: ${theme.colors.text.primary};
  `,
);

export const IconsDoc = () => (
  <StoryContainer>
    <SpecGrid>
      {ICONS.map(({ name, fill }) => (
        <SpecCard
          key={`${name}-${fill}`}
          label={<Token>{name}</Token>}
          preview={
            <SpecPreview $centered $height={48}>
              <IconSample name={name} type={fill ? 'solid' : 'regular'} />
            </SpecPreview>
          }
          meta={`'FILL' ${fill}`}
        />
      ))}
    </SpecGrid>
  </StoryContainer>
);

export const IconSizesDoc = () => (
  <StoryContainer>
    <SpecGrid>
      {ICON_SIZES.map(({ size, rem }) => (
        <SpecCard
          key={size}
          label={<Token>{size}</Token>}
          preview={
            <SpecPreview $centered $height={48}>
              <IconSample name="radio_button_unchecked" type="regular" style={{ fontSize: `${rem}rem` }} />
            </SpecPreview>
          }
          title={`${rem * 16} px`}
          meta={`${rem} rem`}
        />
      ))}
    </SpecGrid>
  </StoryContainer>
);
