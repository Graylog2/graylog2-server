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
import StringUtils from 'util/StringUtils';

const MAX_REASONS = 3;

// Joins the reasons of failed bulk items for a notification: each distinct reason once, at most three, then a count
// of the rest. Empty reasons are dropped. Returns an empty string when nothing is left.
const formatFailureReasons = (explanations: ReadonlyArray<string | undefined | null>) => {
  const reasons = [...new Set(explanations.filter((explanation): explanation is string => !!explanation))];
  const hidden = reasons.length - MAX_REASONS;
  const moreLine = hidden > 0 ? [`And ${hidden} more ${StringUtils.pluralize(hidden, 'reason', 'reasons')}.`] : [];

  return [...reasons.slice(0, MAX_REASONS), ...moreLine].join(' ');
};

export default formatFailureReasons;
