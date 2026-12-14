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
import { Accordion as MantineAccordion } from '@mantine/core';

export const toAccordionKey = <T extends string | null | undefined>(key: T) =>
  typeof key === 'string' ? key.replace(/[^0-9a-zA-Z-]/g, '-').toLowerCase() : key;

type Props = React.PropsWithChildren<{
  activeKey?: string | null;
  className?: string;
  'data-testid'?: string;
  defaultActiveKey?: string;
  id: string;
  onSelect?: (nextKey: string | null) => void;
}>;

const Accordion = ({
  activeKey = undefined,
  children = undefined,
  defaultActiveKey = undefined,
  onSelect = () => {},
  ...restProps
}: Props) => (
  <MantineAccordion
    {...restProps}
    chevronPosition="left"
    value={toAccordionKey(activeKey)}
    defaultValue={toAccordionKey(defaultActiveKey)}
    onChange={onSelect}>
    {children}
  </MantineAccordion>
);

export default Accordion;
