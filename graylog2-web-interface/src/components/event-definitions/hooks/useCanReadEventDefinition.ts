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
import usePermissions from 'hooks/usePermissions';

// Uses the permissions loaded with the current user, which miss grants made since then.
const useCanReadEventDefinition = (id: string | undefined) => {
  const { isPermitted } = usePermissions();

  return !!id && isPermitted(`eventdefinitions:read:${id}`);
};

export default useCanReadEventDefinition;
