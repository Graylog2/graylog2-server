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
import styled from 'styled-components';
import { Field } from 'formik';

import { FormField } from 'components/common';

const DirectionOptions = styled.div`
  display: flex;

  div:first-child {
    margin-right: 5px;
  }
`;

type Props = {
  groupingIndex: number;
};

const Direction = ({ groupingIndex }: Props) => (
  <Field name={`groupBy.groupings.${groupingIndex}.direction`}>
    {({ field: { name, value, onChange, onBlur }, meta: { error } }) => (
      <FormField
        id="group-by-direction"
        label="Direction"
        error={error}
        labelClassName="col-sm-3"
        wrapperClassName="col-sm-7">
        <DirectionOptions>
          <FormField
            checked={value === 'row'}
            formGroupClassName=""
            id={name}
            label="Row"
            onBlur={onBlur}
            onChange={onChange}
            type="radio"
            value="row"
          />
          <FormField
            checked={value === 'column'}
            formGroupClassName=""
            id={name}
            label="Column"
            onBlur={onBlur}
            onChange={onChange}
            type="radio"
            value="column"
          />
        </DirectionOptions>
      </FormField>
    )}
  </Field>
);

export default Direction;
