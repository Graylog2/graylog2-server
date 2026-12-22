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
import { useCallback, useMemo } from 'react';
import styled from 'styled-components';

import FieldType from 'views/logic/fieldtypes/FieldType';
import type { ValueRenderer, ValueRendererProps } from 'views/components/messagelist/decoration/ValueRenderer';
import type FieldUnit from 'views/logic/aggregationbuilder/FieldUnit';
import CustomHighlighting from 'views/components/highlighting/CustomHighlighting';

import ValueActions from './actions/ValueActions';
import TypeSpecificValue from './TypeSpecificValue';
import { useIsInteractiveMode } from './contexts/InteractiveContext';

type Props = {
  className?: string;
  field: string;
  value: any;
  render?: ValueRenderer;
  type?: FieldType;
  unit?: FieldUnit;
};

const ValueActionTitle = styled.span`
  white-space: nowrap;
`;

type TypeSpecificValueWithHighlightProps = {
  field: string;
  value?: any;
  type?: FieldType;
  render?: React.ComponentType<ValueRendererProps>;
  unit?: FieldUnit;
};
const TypeSpecificValueWithHighlight = ({
  field,
  value = undefined,
  type = undefined,
  render = undefined,
  unit = undefined,
}: TypeSpecificValueWithHighlightProps) => (
  <CustomHighlighting field={field} value={value}>
    <TypeSpecificValue field={field} value={value} type={type} render={render} unit={unit} />
  </CustomHighlighting>
);

const defaultRenderer: ValueRenderer = ({ value }: ValueRendererProps) => value;

const InteractiveValue = ({
  className = undefined,
  field,
  value,
  render = defaultRenderer,
  type = FieldType.Unknown,
  unit = undefined,
}: Props) => {
  const RenderComponent: ValueRenderer = useMemo(
    () => render ?? ((props: ValueRendererProps) => props.value),
    [render],
  );
  const Component = useCallback(
    ({ value: componentValue }: { value: any }) => <RenderComponent field={field} value={componentValue} />,
    [RenderComponent, field],
  );
  const element = (
    <TypeSpecificValueWithHighlight field={field} value={value} type={type} render={Component} unit={unit} />
  );

  return (
    <ValueActions className={className} element={element} field={field} type={type} value={value}>
      <ValueActionTitle data-testid="value-actions-title">
        {field} = <TypeSpecificValue field={field} value={value} type={type} truncate />
      </ValueActionTitle>
    </ValueActions>
  );
};

const Value = ({
  className = undefined,
  field,
  value,
  render = defaultRenderer,
  type = undefined,
  unit = undefined,
}: Props) => {
  const _type = type ?? FieldType.Unknown;
  const isInteractive = useIsInteractiveMode();

  return isInteractive ? (
    <InteractiveValue className={className} field={field} value={value} render={render} type={_type} unit={unit} />
  ) : (
    <span className={className}>
      <TypeSpecificValueWithHighlight field={field} value={value} render={render} type={_type} unit={unit} />
    </span>
  );
};

export default Value;
