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
import { useField } from 'formik';

import { ControlLabel, FormGroup, HelpBlock } from 'components/bootstrap';
import SourceCodeEditor from 'components/common/SourceCodeEditor';
import type { CustomFieldComponentProps } from 'views/types';

import { parseVegaSpec, VEGA_DATA_NAME } from './buildVegaSpec';

const validate = (value: string | undefined) => {
  if (!value?.trim()) return 'A Vega specification is required.';

  return parseVegaSpec(value).error;
};

const VegaSpecField = ({ name, title }: CustomFieldComponentProps) => {
  const [{ value }, { error }, { setValue }] = useField<string>({ name, validate });

  return (
    <FormGroup controlId={`${name}-input`} validationState={error ? 'error' : null}>
      <ControlLabel>{title}</ControlLabel>
      <SourceCodeEditor id={`${name}-input`} mode="json" value={value ?? ''} onChange={setValue} height={300} />
      <HelpBlock>
        {error ?? (
          <>
            The aggregation is provided as data set <code>{VEGA_DATA_NAME}</code>, one record per row with a property
            for every grouping field and metric. Width and height follow the widget size. Data, images and links from
            other URLs need to be in the URL allowlist.
          </>
        )}
      </HelpBlock>
    </FormGroup>
  );
};

export default VegaSpecField;
