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
type SubmitError = { status?: number; additional?: { body?: { failed?: boolean } } };

// A refused save whose validation result the form shows inline, so it needs no extra toast.
const isValidationFailure = (error: unknown) => {
  const { status, additional } = (error ?? {}) as SubmitError;

  return status === 400 && !!additional?.body?.failed;
};

export default isValidationFailure;
