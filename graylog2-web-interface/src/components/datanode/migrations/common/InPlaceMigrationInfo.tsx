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

import { Alert } from 'components/bootstrap';

const InPlaceMigrationInfo = () => (
  <Alert bsStyle="info" title="In-Place migration">
    For In-Place migrations, please ensure the configuration of your Data Nodes in <code>datanode.conf</code>,
    specifically the <code>opensearch_data_location</code> configuration option, points to the correct existing
    OpenSearch data directory on every node.
    <br />
    During the time of the migration, both the Data Node&apos;s and the OpenSearch&apos;s system user will need to be
    able to access and write to the data directory. To ensure this, you can run for example
    <br />
    <code>sudo chmod -R 757 &lt;your_data_directory&gt;</code>
  </Alert>
);
export default InPlaceMigrationInfo;
