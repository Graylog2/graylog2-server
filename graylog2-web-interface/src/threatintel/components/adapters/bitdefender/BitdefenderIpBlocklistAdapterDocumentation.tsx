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

const BitdefenderIpBlocklistAdapterDocumentation = () => (
  <div>
    <p style={style}>
      The Bitdefender IP Blocklist data adapter periodically downloads the{' '}
      <ExternalLink href="https://www.bitdefender.com/en-us/business/products/threat-intelligence">
        Bitdefender IP Blocklist
      </ExternalLink>
      , a list of IP addresses associated with high-risk malicious activity, and answers lookups from memory. Lookups
      are therefore fast and do not consume API requests.
    </p>

    <h3 style={style}>Lookup result</h3>
    <p style={style}>
      The single value is <code>true</code> if the IP address is on the blocklist and <code>false</code> otherwise.
      Matches also return the <code>tags</code>, <code>confidence</code>, <code>severity</code> and{' '}
      <code>ip_reputation_score</code> of the address.
    </p>
    <p style={style}>
      The <code>bitdefender_blocklist_lookup_ip</code> pipeline function uses the <code>bitdefender-ip-blocklist</code>{' '}
      lookup table. Enable Bitdefender in <em>System / Configurations / Threat Intelligence Lookup</em> to include it in
      the global <code>threat_intel_lookup_ip</code> function.
    </p>

    <h3 style={style}>Configuration</h3>

    <h5 style={style}>API Token</h5>
    <p style={style}>Your Bitdefender access token. It is stored encrypted.</p>

    <h5 style={style}>Minimum Reputation Score</h5>
    <p style={style}>
      Only IP addresses with an IP reputation score of at least this value are loaded. Lower values add more addresses
      and use more memory. The default is 70.
    </p>

    <h5 style={style}>Refresh Interval</h5>
    <p style={style}>
      How often the blocklist is downloaded, in seconds. If a download fails, the previous list stays in use and the
      error is shown on the data adapter.
    </p>
  </div>
);

export default BitdefenderIpBlocklistAdapterDocumentation;
