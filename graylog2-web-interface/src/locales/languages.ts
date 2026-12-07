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
import { DEFAULT_LANGUAGE } from 'i18n';
import AppConfig from 'util/AppConfig';
import { PSEUDO_LANGUAGE } from 'util/pseudoLocalize';

export type LanguageCode = 'en' | 'de' | typeof PSEUDO_LANGUAGE;

export type Language = {
  code: LanguageCode;
  /** Name of the language in the language itself, so users can find theirs regardless of the current UI language. */
  name: string;
  /** Translations which have not been reviewed yet. */
  beta: boolean;
  /** Only offered in development mode. */
  developmentOnly?: boolean;
  /**
   * Loads the moment and numeral locales, which format dates and numbers. They share the chunk of the translations.
   * English is built into both libraries.
   */
  loadLocales?: () => Promise<unknown>;
  /** Name of the numeral locale, when it differs from the language code. */
  numeralLocale?: string;
};

export { DEFAULT_LANGUAGE };

/**
 * The single list of languages of the interface. A new language also needs its translations in
 * `src/locales/<code>` and a loader per namespace in `registerCoreTranslations.ts`; `locales.test.ts` checks both.
 */
export const LANGUAGES: Array<Language> = [
  { code: 'en', name: 'English', beta: false },
  {
    code: 'de',
    name: 'Deutsch',
    beta: true,
    loadLocales: () =>
      Promise.all([
        import(/* webpackChunkName: "translations-de" */ 'moment/locale/de'),
        import(/* webpackChunkName: "translations-de" */ 'numeral/locales/de'),
      ]),
  },
  { code: PSEUDO_LANGUAGE, name: 'Pseudo', beta: false, developmentOnly: true },
];

export const availableLanguages = () =>
  LANGUAGES.filter(({ developmentOnly }) => !developmentOnly || AppConfig.gl2DevMode());

export const getLanguage = (code: string | undefined): Language =>
  LANGUAGES.find((language) => language.code === code) ?? LANGUAGES[0];

/**
 * Returns the language to use for a stored language code. Stored codes are not validated by the server and can be
 * outdated, e.g. a language which is not offered (anymore) or the development language in production.
 */
export const resolveLanguage = (code: string | undefined): LanguageCode =>
  availableLanguages().find((language) => language.code === code)?.code ?? DEFAULT_LANGUAGE;
