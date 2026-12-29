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
import type { Attribute, Sort } from 'stores/PaginationTypes';
import { SHARED_WITH_OTHERS_ATTRIBUTE } from 'components/permissions/SharedWithOthers/Constants';

const getEventNotificationTableElements = (pluggableAttributes?: {
  attributeNames?: Array<string>;
  attributes?: Array<Attribute>;
}) => {
  const DEFAULT_LAYOUT = {
    entityTableId: 'event_notifications',
    defaultPageSize: 20,
    defaultSort: { attributeId: 'title', direction: 'asc' } as Sort,
    defaultDisplayedAttributes: ['title', 'description', 'type', 'created_at'],
    defaultColumnOrder: [
      'title',
      'description',
      'type',
      'created_at',
      SHARED_WITH_OTHERS_ATTRIBUTE.id,
      ...(pluggableAttributes?.attributeNames || []),
    ],
  };

  const additionalAttributes = [SHARED_WITH_OTHERS_ATTRIBUTE, ...(pluggableAttributes?.attributes || [])];

  return {
    defaultLayout: DEFAULT_LAYOUT,
    additionalAttributes,
  };
};

export default getEventNotificationTableElements;
