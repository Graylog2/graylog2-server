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

import type { ColorScheme } from 'theme/sawmill';
import type { PREFERENCES_THEME_MODE } from 'theme/constants';
import { DEFAULT_LANGUAGE } from 'locales/languages';

import { singleton } from '../logic/singleton';

// An interface, so plugins can add their preferences by augmenting the 'contexts/UserPreferencesContext' module.
export interface UserPreferences {
  enableSmartSearch: boolean;
  updateUnfocussed: boolean;
  searchSidebarIsPinned?: boolean;
  dashboardSidebarIsPinned?: boolean;
  'views.widgetSummary.doNotAskAgain'?: boolean;
  [PREFERENCES_THEME_MODE]?: ColorScheme;
  language?: string;
}

export const defaultUserPreferences = {
  enableSmartSearch: true,
  updateUnfocussed: false,
  searchSidebarIsPinned: false,
  dashboardSidebarIsPinned: false,
  language: DEFAULT_LANGUAGE,
};

const UserPreferencesContext = React.createContext<UserPreferences>(defaultUserPreferences);
export default singleton('contexts.UserPreferencesContext', () => UserPreferencesContext);
