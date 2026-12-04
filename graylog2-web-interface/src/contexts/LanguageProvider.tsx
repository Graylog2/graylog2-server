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
import { useEffect, useState } from 'react';

import i18n from 'i18n';
import Spinner from 'components/common/Spinner';
import applyLanguage from 'util/applyLanguage';
import { resolveLanguage } from 'locales/languages';

type Props = React.PropsWithChildren<{
  language: string;
}>;

/**
 * Applies the language before rendering the children for the first time, so they don't show up in English first.
 *
 * When the language changes later, also by `applyLanguage` being called elsewhere, the children are mounted again.
 * Not everything follows a language change on its own: texts read with `i18n.t` outside of components, memoized
 * values and formatted dates and numbers would keep the previous language.
 */
const LanguageProvider = ({ language: requestedLanguage, children = undefined }: Props) => {
  const language = resolveLanguage(requestedLanguage);
  const [isReady, setIsReady] = useState(() => i18n.language === language);
  const [activeLanguage, setActiveLanguage] = useState(() => i18n.language);

  useEffect(() => {
    i18n.on('languageChanged', setActiveLanguage);

    return () => i18n.off('languageChanged', setActiveLanguage);
  }, []);

  useEffect(() => {
    // If the language can't be applied, the current one stays active.
    applyLanguage(language)
      // eslint-disable-next-line no-console
      .catch((error) => console.error(`Could not apply the language "${language}":`, error))
      .finally(() => setIsReady(true));
  }, [language]);

  if (!isReady) {
    return <Spinner />;
  }

  return <React.Fragment key={activeLanguage}>{children}</React.Fragment>;
};

export default LanguageProvider;
