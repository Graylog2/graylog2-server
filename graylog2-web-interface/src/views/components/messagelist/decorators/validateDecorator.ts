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
import { SearchDecorators } from '@graylog/server-api';

import { extractErrorMessage } from 'util/extractErrorMessage';
import type { Decorator } from 'views/components/messagelist/decorators/Types';

// Resolves to the error message if the backend rejects the decorator configuration, otherwise to `undefined`.
const validateDecorator = ({ id, type, config, order, stream }: Decorator): Promise<string | undefined> =>
  SearchDecorators.validateConfiguration({ id, type, config: config ?? {}, order, stream: stream ?? undefined }).then(
    () => undefined,
    (error: unknown) => extractErrorMessage(error),
  );

export default validateDecorator;
