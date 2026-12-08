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
import * as React from 'react';
import { useState } from 'react';

import { Button } from 'components/bootstrap';
import { FormField } from 'components/common';
import { Col, Row } from 'components/lookup-tables/layout-componets';
import type { LookupTable } from 'logic/lookup-tables/types';
import { usePurgeAllLookupTableKey, usePurgeLookupTableKey } from 'components/lookup-tables/hooks/useLookupTablesAPI';

import { Description } from './lookup-table-show';

const INIT_INPUT = { value: '', valid: false };

type Props = {
  table: LookupTable;
};

function PurgeCache({ table }: Props) {
  const [purgeKey, setPurgeKey] = useState<{ value: string; valid: boolean }>(INIT_INPUT);
  const { purgeLookupTableKey } = usePurgeLookupTableKey();
  const { purgeAllLookupTableKey } = usePurgeAllLookupTableKey();

  const handlePurgeKey = (event: React.SyntheticEvent) => {
    event.preventDefault();

    if (purgeKey.valid) {
      purgeLookupTableKey({ table, key: purgeKey.value }).then(() => {
        setPurgeKey(INIT_INPUT);
      });
    }
  };

  const onChange = (event: React.BaseSyntheticEvent) => {
    const newValue = { ...purgeKey };
    newValue.valid = event.target.value && event.target.value.replace(/\s/g, '').length > 0;
    newValue.value = event.target.value;
    setPurgeKey(newValue);
  };

  const hadlePurgeAll = (event: React.SyntheticEvent) => {
    event.preventDefault();
    purgeAllLookupTableKey(table);
  };

  return (
    <Col $gap="sm">
      <Col $gap="xs">
        <h2>Purge Cache</h2>
        <Description>
          You can purge the complete cache for this lookup table or only the cache entry for a single key.
        </Description>
      </Col>
      <form onSubmit={handlePurgeKey} style={{ width: '100%' }}>
        <fieldset>
          <FormField
            type="text"
            id="purge-key"
            name="purgekey"
            placeholder="Insert key which should be purged"
            label="Key"
            data-testid="purgekey"
            onChange={onChange}
            help="Key to purge from cache"
            required
            value={purgeKey.value}
          />
          <Row $justify="flex-end">
            <Button type="submit" disabled={!purgeKey.valid}>
              Purge key
            </Button>
            <Button type="button" bsStyle="primary" onClick={hadlePurgeAll}>
              Purge all
            </Button>
          </Row>
        </fieldset>
      </form>
    </Col>
  );
}

export default PurgeCache;
