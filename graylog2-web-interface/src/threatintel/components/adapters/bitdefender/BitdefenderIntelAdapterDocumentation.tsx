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

import { ExternalLink } from 'components/common';

const style: React.CSSProperties = { marginBottom: 10 };

const BitdefenderIntelAdapterDocumentation = () => (
  <div>
    <p style={style}>
      The Bitdefender Intelligence data adapter queries the{' '}
      <ExternalLink href="https://www.bitdefender.com/en-us/business/products/threat-intelligence">
        Bitdefender Intelligence API
      </ExternalLink>{' '}
      for each looked up value. Use a lookup table cache to avoid repeated requests for the same value.
    </p>

    <h3 style={style}>Lookup result</h3>
    <p style={style}>
      The single value is <code>true</code> if Bitdefender knows the indicator to be malicious and <code>false</code>{' '}
      otherwise. For CVEs it is the highest available CVSS score. The multi value contains the full Bitdefender record
      (severity, confidence, tags, categories, threat labels, related indicators, ...) plus a{' '}
      <code>threat_indicated</code> field.
    </p>
    <p style={style}>
      The pipeline functions <code>bitdefender_lookup_ip</code>, <code>bitdefender_lookup_domain</code>,{' '}
      <code>bitdefender_lookup_url</code>, <code>bitdefender_lookup_hash</code> and <code>bitdefender_lookup_cve</code>{' '}
      use the lookup tables created by the Bitdefender Threat Intelligence content pack and return flat{' '}
      <code>bitdefender_*</code> fields for use with <code>set_fields()</code>.
    </p>

    <h3 style={style}>Configuration</h3>

    <h5 style={style}>Indicator</h5>
    <p style={style}>
      The type of value the adapter looks up: IP address, domain, URL, file hash (MD5, SHA-1 or SHA-256) or CVE. Values
      that do not match the type are not sent to Bitdefender. Private and reserved IP addresses are never sent.
    </p>

    <h5 style={style}>API Token</h5>
    <p style={style}>
      Your Bitdefender access token, available from the Bitdefender OEM Portal, IntelliZone or your account
      representative. It is stored encrypted and sent in the <code>auth-token</code> request header.
    </p>

    <h5 style={style}>API URL</h5>
    <p style={style}>
      The default of <code>https://reputation.ti.bitdefender.com/reputation</code> should only be changed for testing.
    </p>

    <h5 style={style}>Caching</h5>
    <p style={style}>
      Results carry the validity Bitdefender recommends: the verdict TTL for malicious IP addresses and at most 30
      minutes for domains and URLs. The lookup table cache never keeps a result longer than its own expiration setting.
    </p>
  </div>
);

export default BitdefenderIntelAdapterDocumentation;
