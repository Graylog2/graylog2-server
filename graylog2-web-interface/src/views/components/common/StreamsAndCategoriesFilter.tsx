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
import { useMemo } from 'react';
import * as React from 'react';
import styled from 'styled-components';

import { Select, Icon, InputDescription } from 'components/common';
import type { SelectProps } from 'components/common/Select/Select';
import { FormGroup, ControlLabel } from 'components/bootstrap';
import { defaultCompare } from 'logic/DefaultCompare';
import streamCategoryName from 'logic/streams/streamCategoryName';

type StreamsAndCategoriesOption = {
  label: string;
  value: { id: string; type: 'stream' | 'category' };
};

export type StreamsAndCategoriesSelection = {
  streams: string[];
  categories: string[];
};

const StyledFormGroup = styled(FormGroup)`
  margin-bottom: 0;
`;

const StyledIcon = styled(Icon)`
  width: 24px;
  vertical-align: middle;
`;

const renderOption = (option: StreamsAndCategoriesOption) =>
  option.value.type === 'stream' ? (
    <>{option.label}</>
  ) : (
    <>
      <StyledIcon name={'stacks'} size="xs" />
      {option.label}
    </>
  );

type StreamsAndCategoriesFilterProps = Omit<
  SelectProps<Array<StreamsAndCategoriesOption>, StreamsAndCategoriesOption>,
  'options' | 'value' | 'onChange'
> & {
  onChange: (value: StreamsAndCategoriesSelection) => void;
  value?: StreamsAndCategoriesSelection;
  streams: Array<{ id: string; title: string; categories?: string[] }>;
  streamCategories?: string[] | undefined;
  showStreams?: boolean;
  showCategories?: boolean;
  grouping?: boolean;
  label?: React.ReactNode;
  error?: React.ReactNode;
  help?: React.ReactNode;
};

const StreamsAndCategoriesFilter = ({
  id,
  onChange,
  streams,
  value = undefined,
  streamCategories = undefined,
  required = true,
  showStreams = true,
  showCategories = true,
  grouping = true,
  multi = true,
  label = undefined,
  error = undefined,
  help = undefined,
  ...rest
}: StreamsAndCategoriesFilterProps) => {
  const options = useMemo(() => {
    const sortedCategories =
      showCategories && multi
        ? [...new Set<string>(streams.flatMap((stream) => streamCategories ?? stream?.categories ?? []))]
            .map((category) => ({
              label: streamCategoryName(category),
              value: { id: category, type: 'category' as const },
            }))
            .sort((a: StreamsAndCategoriesOption, b: StreamsAndCategoriesOption) => defaultCompare(a.label, b.label))
        : [];
    const sortedStreams = showStreams
      ? streams
          .map((stream: { id: string; title: string }) => ({
            label: stream.title,
            value: { id: stream.id, type: 'stream' as const },
          }))
          .sort((a: StreamsAndCategoriesOption, b: StreamsAndCategoriesOption) => defaultCompare(a.label, b.label))
      : [];

    return grouping
      ? [...sortedCategories, ...sortedStreams]
      : [...sortedCategories, ...sortedStreams].sort((a: StreamsAndCategoriesOption, b: StreamsAndCategoriesOption) =>
          defaultCompare(a.label, b.label),
        );
  }, [grouping, multi, showCategories, showStreams, streams, streamCategories]);

  if (!options || options.length === 0) return null;

  const selectedOptions = options.filter(
    (o) =>
      (o.value.type === 'stream' && value?.streams?.includes(o.value.id)) ||
      (o.value.type === 'category' && value?.categories?.includes(o.value.id)),
  );

  const handleReactSelectChange = (
    selected: StreamsAndCategoriesOption | ReadonlyArray<StreamsAndCategoriesOption>,
  ) => {
    // eslint-disable-next-line no-nested-ternary
    const selectedArray = Array.isArray(selected) ? selected : selected ? [selected] : [];
    onChange({
      streams: selectedArray.filter((o) => o.value.type === 'stream').map((o) => o.value.id),
      categories: selectedArray.filter((o) => o.value.type === 'category').map((o) => o.value.id),
    });
  };

  return (
    <StyledFormGroup controlId={rest.inputId ?? id} validationState={error ? 'error' : null}>
      {label && <ControlLabel>{label}</ControlLabel>}
      <Select
        {...rest}
        id={id}
        inputId={rest.inputId ?? id}
        onChange={() => {}}
        onReactSelectChange={handleReactSelectChange}
        options={options}
        optionRenderer={renderOption}
        valueRenderer={renderOption}
        value={selectedOptions}
        required={required}
        multi={multi}
      />
      <InputDescription error={error} help={help} />
    </StyledFormGroup>
  );
};

export default StreamsAndCategoriesFilter;
