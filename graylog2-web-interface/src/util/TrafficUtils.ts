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
import moment from 'moment';

type Traffic = {
  [key: string]: number;
};

export const formatTrafficData = (traffic: Traffic) => {
  const dailySums = Object.entries(traffic).reduce((sums, [ts, bytes]) => {
    const day = moment.utc(ts).format('YYYY-MM-DD');

    return sums.set(day, (sums.get(day) ?? 0) + bytes);
  }, new Map<string, number>());

  return Object.fromEntries(
    [...dailySums.entries()]
      .sort(([dayA], [dayB]) => dayA.localeCompare(dayB))
      .map(([day, bytes]) => [moment.utc(day, 'YYYY-MM-DD').toISOString(), bytes]),
  );
};

export default {
  formatTrafficData,
};
