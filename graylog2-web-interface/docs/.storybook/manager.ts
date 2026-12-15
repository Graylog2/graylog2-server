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
import { addons } from 'storybook/manager-api';

import STORYBOOK_UI_THEME_EVENT from './storybookUiTheme';
import type { StorybookUiTheme } from './storybookUiTheme';

const STYLE_ID = 'luma-storybook-ui';

const storybookUiCss = (iconColor: string) => `
  .sidebar-container svg,
  [data-testid='sb-preview-toolbar'] svg {
    color: ${iconColor} !important;
  }

  /* The selected sidebar item keeps its own icon color so it stays readable on the highlight. */
  .sidebar-container [data-selected='true'] svg {
    color: inherit !important;
  }

  div:has(> div > .sidebar-container) {
    border-right: none !important;
  }

  .sb-bar[data-testid='sb-preview-toolbar'] {
    box-shadow: none !important;
  }

  .sidebar-container img[alt='Graylog Design System'] {
    height: 38px;
    width: auto;
    max-height: none;
  }
`;

const applyStorybookUiStyles = (iconColor: string) => {
  let style = document.getElementById(STYLE_ID);

  if (!style) {
    style = document.createElement('style');
    style.id = STYLE_ID;
    document.head.appendChild(style);
  }

  style.textContent = storybookUiCss(iconColor);
};

addons.register('graylog/storybook-ui-theme', (api) => {
  api.on(STORYBOOK_UI_THEME_EVENT, ({ theme, iconColor }: StorybookUiTheme) => {
    api.setOptions({ theme });
    applyStorybookUiStyles(iconColor);
  });
});
