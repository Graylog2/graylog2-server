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

import { Input } from 'components/bootstrap';
import type { ValidationState } from 'components/common/types';

import ApiTokenInput from './ApiTokenInput';
import type { ApiTokenValue, BitdefenderIpBlocklistConfig } from './bitdefenderConfig';

type Props = {
  config: BitdefenderIpBlocklistConfig;
  handleFormEvent: (event: React.ChangeEvent<HTMLInputElement>) => void;
  setFieldValue: (field: string, value: unknown) => void;
  validationState: (fieldName: string) => ValidationState;
  validationMessage: (fieldName: string, defaultText: string) => React.ReactElement | string;
};

const BitdefenderIpBlocklistAdapterFieldSet = ({
  config,
  handleFormEvent,
  setFieldValue,
  validationState,
  validationMessage,
}: Props) => (
  <fieldset>
    <ApiTokenInput
      value={config.api_token}
      onChange={(apiToken: ApiTokenValue) => setFieldValue('config.api_token', apiToken)}
      help={validationMessage('api_token', 'Your Bitdefender IP Blocklist access token. It is stored encrypted.')}
      validationState={validationState('api_token')}
    />
    <Input
      type="number"
      id="min_reputation_score"
      name="min_reputation_score"
      label="Minimum Reputation Score"
      required
      min={1}
      max={99}
      onChange={handleFormEvent}
      help={validationMessage(
        'min_reputation_score',
        'Only IP addresses with an IP reputation score of at least this value (1-99) are loaded. Bitdefender recommends 70.',
      )}
      bsStyle={validationState('min_reputation_score')}
      value={config.min_reputation_score}
      labelClassName="col-sm-3"
      wrapperClassName="col-sm-9"
    />
    <Input
      type="number"
      id="refresh_interval"
      name="refresh_interval"
      label="Refresh Interval"
      required
      min={600}
      onChange={handleFormEvent}
      help={validationMessage('refresh_interval', 'How often the blocklist is downloaded, in seconds (minimum 600).')}
      bsStyle={validationState('refresh_interval')}
      value={config.refresh_interval}
      labelClassName="col-sm-3"
      wrapperClassName="col-sm-9"
    />
    <Input
      type="text"
      id="api_url"
      name="api_url"
      label="Blocklist URL"
      required
      onChange={handleFormEvent}
      help={validationMessage('api_url', 'URL of the Bitdefender IP Blocklist endpoint.')}
      bsStyle={validationState('api_url')}
      value={config.api_url}
      labelClassName="col-sm-3"
      wrapperClassName="col-sm-9"
    />
    <Input
      type="text"
      id="http_user_agent"
      name="http_user_agent"
      label="HTTP User-Agent"
      required
      onChange={handleFormEvent}
      help={validationMessage('http_user_agent', 'The User-Agent header that is sent with blocklist requests.')}
      bsStyle={validationState('http_user_agent')}
      value={config.http_user_agent}
      labelClassName="col-sm-3"
      wrapperClassName="col-sm-9"
    />
    <Input
      type="number"
      id="http_connect_timeout"
      name="http_connect_timeout"
      label="HTTP Connect Timeout"
      required
      onChange={handleFormEvent}
      help={validationMessage('http_connect_timeout', 'HTTP connection timeout in milliseconds.')}
      bsStyle={validationState('http_connect_timeout')}
      value={config.http_connect_timeout}
      labelClassName="col-sm-3"
      wrapperClassName="col-sm-9"
    />
    <Input
      type="number"
      id="http_read_timeout"
      name="http_read_timeout"
      label="HTTP Read Timeout"
      required
      onChange={handleFormEvent}
      help={validationMessage(
        'http_read_timeout',
        'HTTP read timeout in milliseconds. The blocklist can be large, keep this generous.',
      )}
      bsStyle={validationState('http_read_timeout')}
      value={config.http_read_timeout}
      labelClassName="col-sm-3"
      wrapperClassName="col-sm-9"
    />
  </fieldset>
);

export default BitdefenderIpBlocklistAdapterFieldSet;
