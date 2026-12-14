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
import type { ThemeVars } from 'storybook/theming';

import STORYBOOK_UI_THEME_EVENT from './storybookUiTheme';

addons.register('graylog/storybook-ui-theme', (api) => {
  api.on(STORYBOOK_UI_THEME_EVENT, (theme: ThemeVars) => {
    api.setOptions({ theme });
    // The dark mode styles in storybookUi.ts use this class.
    document.body.classList.toggle('dark', theme.base === 'dark');
  });
});
