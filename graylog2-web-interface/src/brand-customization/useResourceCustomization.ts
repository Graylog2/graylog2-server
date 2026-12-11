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
import type { BrandingResource, BrandingResourceKey } from 'util/AppConfig';
import AppConfig from 'util/AppConfig';
import Version from 'util/Version';

const defaultResourcesUrls: Record<BrandingResourceKey, string> = {
  // eslint-disable-next-line graylog/no-literal-product-name -- repository URL
  stream_rule_matcher_code: `https://github.com/Graylog2/graylog2-server/tree/${Version.getMajorAndMinorVersion()}/graylog2-server/src/main/java/org/graylog2/streams/matchers`,
  contact_support: 'https://support.graylog.org/portal',
  contact_us: 'https://www.graylog.org/community-support/',
  marketplace: 'https://marketplace.graylog.org/',
  forwarder_download_url: 'https://www.graylog.org/downloads/',
};

const useResourceCustomization = (brandingKey: BrandingResourceKey): BrandingResource => {
  const resource = AppConfig?.branding?.()?.resources?.[brandingKey];

  return { enabled: resource?.enabled !== false, url: resource?.url ?? defaultResourcesUrls[brandingKey] };
};

export default useResourceCustomization;
