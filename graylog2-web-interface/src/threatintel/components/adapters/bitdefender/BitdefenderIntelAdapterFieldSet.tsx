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
import { Select } from 'components/common';
import type { ValidationState } from 'components/common/types';

import ApiTokenInput from './ApiTokenInput';
import type { ApiTokenValue, BitdefenderIntelConfig } from './bitdefenderConfig';
import { BITDEFENDER_INDICATORS } from './bitdefenderConfig';

type Props = {
  config: BitdefenderIntelConfig;
  updateConfig: (newConfig: BitdefenderIntelConfig) => void;
  handleFormEvent: (event: React.ChangeEvent<HTMLInputElement>) => void;
  setFieldValue: (field: string, value: unknown) => void;
  validationState: (fieldName: string) => ValidationState;
  validationMessage: (fieldName: string, defaultText: string) => React.ReactElement | string;
};

const BitdefenderIntelAdapterFieldSet = ({
  config,
  updateConfig,
  handleFormEvent,
  setFieldValue,
  validationState,
  validationMessage,
}: Props) => (
  <fieldset>
    <Input
      id="indicator"
      label="Indicator"
      required
      help={validationMessage('indicator', 'The type of value this data adapter looks up.')}
      bsStyle={validationState('indicator')}
      labelClassName="col-sm-3"
      wrapperClassName="col-sm-9">
      <Select
        placeholder="Select indicator"
        clearable={false}
        options={BITDEFENDER_INDICATORS}
        onChange={(indicator: string) => updateConfig({ ...config, indicator })}
        value={config.indicator}
      />
    </Input>
    <ApiTokenInput
      value={config.api_token}
      onChange={(apiToken: ApiTokenValue) => setFieldValue('config.api_token', apiToken)}
      help={validationMessage('api_token', 'Your Bitdefender Intelligence API access token. It is stored encrypted.')}
      validationState={validationState('api_token')}
    />
    <Input
      type="text"
      id="api_url"
      name="api_url"
      label="API URL"
      required
      onChange={handleFormEvent}
      help={validationMessage('api_url', 'URL of the Bitdefender Intelligence API.')}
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
      help={validationMessage('http_user_agent', 'The User-Agent header that is sent with API requests.')}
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
      help={validationMessage('http_read_timeout', 'HTTP read timeout in milliseconds.')}
      bsStyle={validationState('http_read_timeout')}
      value={config.http_read_timeout}
      labelClassName="col-sm-3"
      wrapperClassName="col-sm-9"
    />
  </fieldset>
);

export default BitdefenderIntelAdapterFieldSet;
