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
import type { Preview } from '@storybook/react-webpack5';
import { addons } from 'storybook/preview-api';
import { GLOBALS_UPDATED, SET_GLOBALS } from 'storybook/internal/core-events';
import type { Globals } from 'storybook/internal/types';

import { COLOR_SCHEME_DARK, COLOR_SCHEME_LIGHT } from 'theme/sawmill';

import { withGraylogTheme } from './withGraylogTheme';
import { lightTheme, darkTheme, UI_ICON_COLORS } from './storybook-theme';
import { DocsContainer } from './DocsContainer';
import { COLOR_SCHEME_GLOBAL, colorSchemeFromGlobals } from './colorScheme';
import STORYBOOK_UI_THEME_EVENT from './storybookUiTheme';
import type { StorybookUiTheme } from './storybookUiTheme';

const channel = addons.getChannel();
const sendStorybookUiTheme = ({ globals }: { globals: Globals }) => {
  const isDark = colorSchemeFromGlobals(globals) === COLOR_SCHEME_DARK;
  const uiTheme: StorybookUiTheme = {
    theme: isDark ? darkTheme : lightTheme,
    iconColor: isDark ? UI_ICON_COLORS.dark : UI_ICON_COLORS.light,
  };

  channel.emit(STORYBOOK_UI_THEME_EVENT, uiTheme);
};

channel.on(SET_GLOBALS, sendStorybookUiTheme);
channel.on(GLOBALS_UPDATED, sendStorybookUiTheme);

export const decorators = [withGraylogTheme];

const preview: Preview = {
  parameters: {
    controls: {
      matchers: {
        color: /(background|color)$/i,
        date: /Date$/i,
      },
    },
    docs: {
      container: DocsContainer,
    },
  },
  globalTypes: {
    [COLOR_SCHEME_GLOBAL]: {
      description: 'Color scheme',
      toolbar: {
        title: 'Color scheme',
        icon: 'mirror',
        items: [
          { value: COLOR_SCHEME_LIGHT, icon: 'sun', title: 'Light' },
          { value: COLOR_SCHEME_DARK, icon: 'moon', title: 'Dark' },
        ],
        dynamicTitle: true,
      },
    },
  },
  initialGlobals: {
    [COLOR_SCHEME_GLOBAL]: COLOR_SCHEME_DARK,
  },
};

export default preview;
