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
import React from 'react';

import type { BitdefenderIpBlocklistConfig } from './bitdefenderConfig';
import { isApiTokenSet } from './bitdefenderConfig';

type Props = {
  dataAdapter: {
    config: BitdefenderIpBlocklistConfig;
  };
};

const BitdefenderIpBlocklistAdapterSummary = ({ dataAdapter: { config } }: Props) => (
  <dl>
    <dt>API Token</dt>
    <dd>{isApiTokenSet(config.api_token) ? '******' : 'Not configured'}</dd>
    <dt>Minimum Reputation Score</dt>
    <dd>{config.min_reputation_score}</dd>
    <dt>Refresh Interval</dt>
    <dd>{config.refresh_interval} s</dd>
    <dt>Blocklist URL</dt>
    <dd>{config.api_url}</dd>
    <dt>HTTP User-Agent</dt>
    <dd>{config.http_user_agent}</dd>
    <dt>HTTP Connect Timeout</dt>
    <dd>{config.http_connect_timeout} ms</dd>
    <dt>HTTP Read Timeout</dt>
    <dd>{config.http_read_timeout} ms</dd>
  </dl>
);

export default BitdefenderIpBlocklistAdapterSummary;
