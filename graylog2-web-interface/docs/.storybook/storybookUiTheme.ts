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
import type { ThemeVars } from 'storybook/theming';

// The Storybook UI can't import the Graylog theme, so the preview sends it the theme and icon color that match the color scheme.
const STORYBOOK_UI_THEME_EVENT = 'graylog/storybook-ui-theme';

export type StorybookUiTheme = { theme: ThemeVars; iconColor: string };

export default STORYBOOK_UI_THEME_EVENT;
