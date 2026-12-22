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
import { useTranslation } from 'react-i18next';

import { PREFERENCES_THEME_MODE } from 'theme/constants';
import { ReadOnlyFormGroup } from 'components/common';
import Store from 'logic/local-storage/Store';
import type User from 'logic/users/User';
import SectionComponent from 'components/common/Section/SectionComponent';
import { DEFAULT_LANGUAGE, getLanguage } from 'locales/languages';
import LanguageLabel from 'components/users/languages/LanguageLabel';
import { readOnlyUserLanguage } from 'util/applyLanguage';

type Props = {
  user: User;
};

const defaultPreferences = {
  enableSmartSearch: false,
  updateUnfocussed: false,
  searchSidebarIsPinned: false,
  dashboardSidebarIsPinned: false,
  language: DEFAULT_LANGUAGE,
};

const PreferencesSection = ({ user: { preferences: databasePreferences, readOnly } }: Props) => {
  const { t } = useTranslation('users');
  let preferences = databasePreferences || defaultPreferences;

  if (readOnly) {
    const localStoragePreferences = {
      searchSidebarIsPinned: Store.get<boolean>('searchSidebarIsPinned'),
      dashboardSidebarIsPinned: Store.get<boolean>('dashboardSidebarIsPinned'),
      [PREFERENCES_THEME_MODE]: Store.get<string>(PREFERENCES_THEME_MODE),
      language: readOnlyUserLanguage(),
    };
    preferences = { ...preferences, ...localStoragePreferences } as typeof preferences;
  }

  const { enableSmartSearch, updateUnfocussed, searchSidebarIsPinned, dashboardSidebarIsPinned, language } =
    preferences;

  return (
    <SectionComponent title={t('user_details.preferences.title')}>
      <ReadOnlyFormGroup
        label={t('user_details.preferences.search_autocompletion')}
        value={enableSmartSearch ?? false}
      />
      <ReadOnlyFormGroup label={t('user_details.preferences.update_unfocused')} value={updateUnfocussed ?? false} />
      <ReadOnlyFormGroup
        label={t('user_details.preferences.pin_search_sidebar')}
        value={searchSidebarIsPinned ?? false}
      />
      <ReadOnlyFormGroup
        label={t('user_details.preferences.pin_dashboard_sidebar')}
        value={dashboardSidebarIsPinned ?? false}
      />
      <ReadOnlyFormGroup
        label={t('user_details.preferences.theme_mode')}
        value={preferences?.[PREFERENCES_THEME_MODE] ?? t('user_details.preferences.not_configured')}
      />
      <ReadOnlyFormGroup
        label={t('user_details.preferences.language')}
        value={<LanguageLabel language={getLanguage(language)} />}
      />
    </SectionComponent>
  );
};

export default PreferencesSection;
