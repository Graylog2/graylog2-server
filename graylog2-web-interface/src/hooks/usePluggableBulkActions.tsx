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
import { useRef } from 'react';

import usePluginEntities from 'hooks/usePluginEntities';

type BulkActionKey =
  | 'views.components.widgets.messageTable.messageBulkActions'
  | 'views.components.dashboardBulkActions'
  | 'views.components.savedSearchBulkActions';

const usePluggableBulkActions = (
  pluginKey: BulkActionKey,
): {
  pluggableBulkActions: React.ReactNode;
  pluggableBulkActionModals: React.ReactNode;
} => {
  const modalRefs = useRef({});
  const pluggableActions = usePluginEntities(pluginKey);
  const availableActions = pluggableActions.filter((action) => (action.useCondition ? !!action.useCondition() : true));

  if (!availableActions.length) return { pluggableBulkActions: null, pluggableBulkActionModals: null };

  const actions = availableActions.map(({ component: PluggableBulkAction, key }) => (
    <PluggableBulkAction key={`bulk-action-${key}`} modalRef={() => modalRefs.current[key]} />
  ));

  const actionModals = availableActions
    .filter(({ modal }) => !!modal)
    .map(({ modal: ActionModal, key }) => (
      <ActionModal
        key={`bulk-action-modal-${key}`}
        ref={(r) => {
          modalRefs.current[key] = r;
        }}
      />
    ));

  return { pluggableBulkActions: actions, pluggableBulkActionModals: actionModals };
};

export default usePluggableBulkActions;
