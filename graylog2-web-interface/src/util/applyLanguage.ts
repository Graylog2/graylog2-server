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
import moment from 'moment';
import numeral from 'numeral';

import i18n, { loadLanguage } from 'i18n';
import Store from 'logic/local-storage/Store';
import { DEFAULT_LANGUAGE, getLanguage, resolveLanguage } from 'locales/languages';

const LAST_LANGUAGE_KEY = 'language';
const READ_ONLY_USER_LANGUAGE_KEY = 'readOnlyUserLanguage';

/** Language of the last logged in user, used for pages shown before login. */
export const lastLanguage = () => resolveLanguage(Store.get<string>(LAST_LANGUAGE_KEY));

/**
 * Read-only users, like the built-in admin, can't save preferences, so their language is kept in the browser.
 * It is separate from the last language, so they don't get the language of whoever was logged in before.
 */
export const readOnlyUserLanguage = () => resolveLanguage(Store.get<string>(READ_ONLY_USER_LANGUAGE_KEY));

export const saveReadOnlyUserLanguage = (language: string) => Store.set(READ_ONLY_USER_LANGUAGE_KEY, language);

let latestRequest = 0;
let activeMomentLocale: string = DEFAULT_LANGUAGE;

/**
 * Switches translations, dates and numbers to a language. Everything is loaded before anything switches, and the
 * translations switch last, because that is what renders the interface again.
 */
const applyLanguage = async (requestedLanguage: string) => {
  const language = resolveLanguage(requestedLanguage);
  const { loadLocales, numeralLocale = language } = getLanguage(language);

  latestRequest += 1;
  const request = latestRequest;

  await Promise.all([
    loadLanguage(language),
    // Without its locales, a language keeps the English formats.
    // eslint-disable-next-line no-console
    loadLocales?.().catch((error) => console.error(`Could not load the "${language}" locales:`, error)),
  ]);

  // Loading a moment locale activates it as a side effect, which must not outlive a request which lost.
  moment.locale(activeMomentLocale);

  // A language requested in the meantime wins, regardless of which one finished loading first.
  if (request !== latestRequest) {
    return;
  }

  // Both fall back to English for languages without a locale, instead of keeping the previous language.
  activeMomentLocale = moment.locales().includes(language) ? language : DEFAULT_LANGUAGE;
  moment.locale(activeMomentLocale);
  numeral.locale(numeral.locales[numeralLocale] ? numeralLocale : DEFAULT_LANGUAGE);
  Store.set(LAST_LANGUAGE_KEY, language);

  await i18n.changeLanguage(language);
};

export default applyLanguage;
