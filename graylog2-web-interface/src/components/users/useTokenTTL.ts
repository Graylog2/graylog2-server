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
import { useState } from 'react';

import { ConfigurationType } from 'components/configurations/ConfigurationTypes';
import useClusterConfig from 'hooks/useClusterConfig';

const FallbackDefaultTokenTTL = 'P30D';

const useTokenTTL = (
  forceDefaultTokenTTL?: string,
): {
  tokenTtl: string;
  defaultTokenTtl: string;
  setTokenTtl: (ttl: string) => void;
  resetTokenTtl: () => void;
} => {
  const [selectedTokenTtl, setTokenTtl] = useState<string | undefined>();
  const { data: userConfig } = useClusterConfig(ConfigurationType.USER_CONFIG, { enabled: !forceDefaultTokenTTL });
  const defaultTokenTtl = forceDefaultTokenTTL || userConfig?.default_ttl_for_new_tokens || FallbackDefaultTokenTTL;

  return {
    tokenTtl: selectedTokenTtl ?? defaultTokenTtl,
    defaultTokenTtl,
    setTokenTtl,
    resetTokenTtl: () => setTokenTtl(undefined),
  };
};

export default useTokenTTL;
