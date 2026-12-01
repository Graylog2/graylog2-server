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
import { useCallback, useEffect } from 'react';
import omit from 'lodash/omit';

import { ConfigurationType } from 'components/configurations/ConfigurationTypes';
import { ConfigurationsStore, ConfigurationsActions } from 'stores/configurations/ConfigurationsStore';
import type { WelcomePageConfigType } from 'components/common/types';
import { DEFAULT_WELCOME_PAGE_CONFIG } from 'logic/welcome/welcomePageConfig';
import { useStore } from 'stores/connect';

type WelcomePageConfig = {
  metricsEnabled: boolean;
  /** Markdown shown by widgets without results, keyed by the title of the widget. */
  emptyStates: { [widgetTitle: string]: string };
  /** Stores the text for a widget, a blank text removes it. Needs permissions to edit the configuration. */
  setEmptyState: (widgetTitle: string, text: string | undefined) => Promise<unknown>;
};

const useWelcomePageConfig = (): WelcomePageConfig => {
  const configuration = useStore(
    ConfigurationsStore,
    (state) => state?.configuration[ConfigurationType.WELCOME_PAGE_CONFIG] as WelcomePageConfigType,
  );

  useEffect(() => {
    ConfigurationsActions.list(ConfigurationType.WELCOME_PAGE_CONFIG);
  }, []);

  const disableMetrics = configuration?.disable_metrics ?? DEFAULT_WELCOME_PAGE_CONFIG.disable_metrics;

  const emptyStates = configuration?.empty_states ?? DEFAULT_WELCOME_PAGE_CONFIG.empty_states;

  const setEmptyState = useCallback(
    (widgetTitle: string, text: string | undefined) => {
      const others = omit(emptyStates, widgetTitle);

      return ConfigurationsActions.update(ConfigurationType.WELCOME_PAGE_CONFIG, {
        ...(configuration ?? DEFAULT_WELCOME_PAGE_CONFIG),
        empty_states: text?.trim() ? { ...others, [widgetTitle]: text } : others,
      });
    },
    [configuration, emptyStates],
  );

  return { metricsEnabled: !disableMetrics, emptyStates, setEmptyState };
};

export default useWelcomePageConfig;
