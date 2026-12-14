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

import TabBar, { TabButton } from 'components/common/TabBar';

type Props<Value extends string> = {
  items: Array<{ value: Value; title: React.ReactNode }>;
  value: Value;
  onChange: (value: Value) => void;
  'aria-label'?: string;
};

/**
 * Tabs that switch between sections of the same view without changing the URL, e.g. in an expanded table row.
 * They look like `NavTabs`. Render the content of the active section next to them.
 */
const SectionTabs = <Value extends string>({
  items,
  value,
  onChange,
  'aria-label': ariaLabel = undefined,
}: Props<Value>) => (
  <TabBar activeKey={value} role="tablist" aria-label={ariaLabel}>
    {items.map((item) => {
      const isActive = item.value === value;

      return (
        <TabButton
          key={item.value}
          bsStyle="transparent"
          showOverflow
          role="tab"
          aria-selected={isActive}
          className={isActive ? 'active' : undefined}
          onClick={() => {
            if (!isActive) {
              onChange(item.value);
            }
          }}>
          {item.title}
        </TabButton>
      );
    })}
  </TabBar>
);

export default SectionTabs;
