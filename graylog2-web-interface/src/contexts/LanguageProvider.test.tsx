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
import { useEffect } from 'react';
import { act, render, screen } from 'wrappedTestingLibrary';
import { useTranslation } from 'react-i18next';
import moment from 'moment';

import i18n, { changeLanguage, registerTranslations } from 'i18n';
import Store from 'logic/local-storage/Store';
import applyLanguage, { lastLanguage } from 'util/applyLanguage';

import LanguageProvider from './LanguageProvider';

const Greeting = () => {
  const { t } = useTranslation('test-provider');

  return <span>{t('greeting')}</span>;
};

const loadGerman = () => Promise.resolve({ default: { greeting: 'Hallo' } });

describe('LanguageProvider', () => {
  beforeAll(() => {
    registerTranslations('test-provider', { greeting: 'Hello' }, { de: loadGerman });
  });

  afterEach(async () => {
    Store.delete('language');
    await changeLanguage('en');
  });

  it('renders children only in the requested language', async () => {
    render(
      <LanguageProvider language="de">
        <Greeting />
      </LanguageProvider>,
    );

    await screen.findByText('Hallo');

    expect(screen.queryByText('Hello')).not.toBeInTheDocument();
  });

  it('switches language of rendered children', async () => {
    const { rerender } = render(
      <LanguageProvider language="en">
        <Greeting />
      </LanguageProvider>,
    );

    await screen.findByText('Hello');

    rerender(
      <LanguageProvider language="de">
        <Greeting />
      </LanguageProvider>,
    );

    await screen.findByText('Hallo');
  });

  it('mounts children again when the language changes, so everything follows the change', async () => {
    const onMount = jest.fn();
    const Child = () => {
      useEffect(onMount, []);

      return <Greeting />;
    };

    render(
      <LanguageProvider language="en">
        <Child />
      </LanguageProvider>,
    );

    await screen.findByText('Hello');

    expect(onMount).toHaveBeenCalledTimes(1);

    // Like the user menu of read-only users, which applies the language directly.
    await act(() => applyLanguage('de'));

    await screen.findByText('Hallo');

    expect(onMount).toHaveBeenCalledTimes(2);
  });

  it('uses English for a language which is not offered', async () => {
    render(
      <LanguageProvider language="xx">
        <Greeting />
      </LanguageProvider>,
    );

    await screen.findByText('Hello');

    expect(lastLanguage()).toBe('en');
  });

  it('ends up with the language requested last, regardless of loading order', async () => {
    let finishGerman: () => void;
    const slowGerman = () =>
      new Promise<{ default: { greeting: string } }>((resolve) => {
        finishGerman = () => resolve({ default: { greeting: 'Hallo' } });
      });

    registerTranslations('test-provider-slow', { greeting: 'Hello' }, { de: slowGerman });

    const german = applyLanguage('de');
    const english = applyLanguage('en');

    await english;
    finishGerman();
    await german;

    expect(i18n.language).toBe('en');
    expect(moment.locale()).toBe('en');
  });

  it('remembers the language for pages shown before login', async () => {
    render(
      <LanguageProvider language="de">
        <Greeting />
      </LanguageProvider>,
    );

    await screen.findByText('Hallo');

    expect(lastLanguage()).toBe('de');
  });
});
