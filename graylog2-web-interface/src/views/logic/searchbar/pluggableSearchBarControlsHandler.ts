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
import merge from 'lodash/merge';

import UserNotification from 'util/UserNotification';
import type { SearchBarControl, CombinedSearchBarFormValues, HandlerContext } from 'views/types';
import usePluginEntities from 'hooks/usePluginEntities';
import type Widget from 'views/logic/widgets/Widget';
import type Query from 'views/logic/queries/Query';
import type { ViewsDispatch } from 'views/stores/useViewsDispatch';

const executeSafely = <T extends () => ReturnType<T>>(
  fn: T,
  errorMessage: string,
  fallbackResult?: ReturnType<T>,
): ReturnType<T> => {
  try {
    return fn();
  } catch (e) {
    // eslint-disable-next-line no-console
    console.error(`${errorMessage}: ${e}`);
    UserNotification.error(`${errorMessage}: ${e}`);
  }

  return fallbackResult;
};

// Named as a hook so the React Compiler does not cache its result and skip the plugin hooks on re-renders.
const useInitialValuesFromPlugins = <T>(
  currentQuery: T,
  initialValuesHandler: Array<(entity: T) => { [key: string]: any }>,
) => {
  const _initialValues = initialValuesHandler.map((useInitialValues) =>
    executeSafely(
      // eslint-disable-next-line react-hooks/rules-of-hooks -- the list of plugin hooks does not change between renders
      () => useInitialValues(currentQuery),
      'An error occurred when collecting initial search bar form values from a plugin',
      {},
    ),
  );

  return merge({}, ..._initialValues);
};

// Collects the values of all controls, also of currently unavailable ones, so the number of hook calls does not change.
export const useInitialSearchValues = (currentQuery?: Query) => {
  const initialValuesHandler = usePluginEntities('views.components.searchBar')
    .map(({ useInitialSearchValues: useInitialValues }) => useInitialValues)
    .filter((useInitialValues) => !!useInitialValues);

  return useInitialValuesFromPlugins(currentQuery, initialValuesHandler);
};

export const useInitialDashboardWidgetValues = (currentWidget: Widget) => {
  const initialValuesHandler = usePluginEntities('views.components.searchBar')
    .map(({ useInitialDashboardWidgetValues: useInitialValues }) => useInitialValues)
    .filter((useInitialValues) => !!useInitialValues);

  return useInitialValuesFromPlugins(currentWidget, initialValuesHandler);
};

const executeSubmitHandler = async <T>(
  dispatch: ViewsDispatch,
  values: CombinedSearchBarFormValues,
  submitHandlers: Array<
    (values: CombinedSearchBarFormValues, dispatch: ViewsDispatch, entity?: T) => Promise<T | void>
  >,
  currentEntity?: T,
): Promise<T> => {
  let updatedEntity = currentEntity;

  for (const submitHandler of submitHandlers) {
    // eslint-disable-next-line no-await-in-loop,no-loop-func
    const entityWithPluginData = await submitHandler(values, dispatch, updatedEntity).catch((e) => {
      const errorMessage = `An error occurred when executing a submit handler from a plugin: ${e}`;
      // eslint-disable-next-line no-console
      console.error(errorMessage);
      UserNotification.error(errorMessage);

      return updatedEntity;
    });

    if (entityWithPluginData) {
      updatedEntity = entityWithPluginData;
    }
  }

  return updatedEntity;
};

export const executeSearchSubmitHandler = (
  dispatch: ViewsDispatch,
  values: CombinedSearchBarFormValues,
  pluggableSearchBarControls: Array<SearchBarControl>,
  currentQuery?: Query,
) => {
  const pluginSubmitHandlers = pluggableSearchBarControls
    ?.map((control) => control.onSearchSubmit)
    .filter((pluginData) => !!pluginData);

  return executeSubmitHandler(dispatch, values, pluginSubmitHandlers, currentQuery);
};

export const executeDashboardWidgetSubmitHandler = (
  dispatch: ViewsDispatch,
  values: CombinedSearchBarFormValues,
  pluggableSearchBarControls: Array<SearchBarControl>,
  currentWidget: Widget,
) => {
  const pluginSubmitHandlers = pluggableSearchBarControls
    ?.map((control) => control.onDashboardWidgetSubmit)
    .filter((pluginData) => !!pluginData);

  return executeSubmitHandler(dispatch, values, pluginSubmitHandlers, currentWidget);
};

export const pluggableValidationPayload = (
  values: CombinedSearchBarFormValues,
  context: HandlerContext,
  pluggableSearchBarControls: Array<SearchBarControl> = [],
) => {
  const validationPayloadHandler = pluggableSearchBarControls
    .map((control) => control.validationPayload)
    .filter((validationPayloadFn) => !!validationPayloadFn);
  const validationPayload: Array<{ [key: string]: any }> = validationPayloadHandler.map((validationPayloadFn) =>
    executeSafely(
      () => validationPayloadFn(values, context),
      'An error occurred when preparing search bar validation for a plugin',
      {},
    ),
  );

  return merge({}, ...validationPayload);
};

export const validatePluggableValues = (
  values: CombinedSearchBarFormValues,
  context: HandlerContext,
  pluggableSearchBarControls: Array<SearchBarControl> = [],
) => {
  const validationHandler = pluggableSearchBarControls
    .map((control) => control.onValidate)
    .filter((onValidate) => !!onValidate);

  const errors = validationHandler.map((onValidate) =>
    executeSafely(
      () => onValidate(values, context),
      'An error occurred when validating search bar values from a plugin',
      {},
    ),
  );

  return merge({}, ...errors);
};
