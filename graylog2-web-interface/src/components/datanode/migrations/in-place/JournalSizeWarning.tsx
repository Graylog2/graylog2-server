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
import useProductName from 'brand-customization/useProductName';

const JournalSizeWarning = () => {
  const productName = useProductName();

  return (
    <Alert bsStyle="warning" title="Journal size warning">
      <p>
        Please note that during migration you will have to stop processing on your {productName} node, this will result
        in the journal growing in size. Therefore you will have to increase your journal volume size during the Journal
        size downsize step or earlier.
      </p>
    </Alert>
  );
};

export default JournalSizeWarning;
