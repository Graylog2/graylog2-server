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
import { forwardRef } from 'react';
import styled from 'styled-components';

import { Badge } from 'components/bootstrap';
import Icon from 'components/common/Icon';
import useExpandedSections from 'components/common/EntityDataTable/hooks/useExpandedSections';
import { formatReadableNumber } from 'util/NumberFormatting';

const CountText = styled.span`
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
`;

const ExpandIcon = styled(Icon)`
  flex-shrink: 0;
`;

type Props = {
  entityId: string;
  section: string;
  // Names the section's content in the button title, e.g. "stream rules" for "Show stream rules".
  label: string;
} & (
  | { count: number; abbreviate?: boolean; children?: never }
  // Custom content replaces the count, e.g. a count per category.
  | { children: React.ReactNode; count?: never; abbreviate?: never }
);

/**
 * Count of the items in an expanded section. Clicking it opens the row on that section.
 * Instead of a single count, it can render custom content passed as children.
 */
// Forwards the ref, since cells wrap the count in a tooltip.
const ExpandedSectionCount = (
  { entityId, section, count = undefined, label, abbreviate = false, children = undefined }: Props,
  ref: React.ForwardedRef<HTMLElement>,
) => {
  const { expandedSections, toggleSection } = useExpandedSections();
  const isActive = expandedSections?.[entityId]?.includes(section) ?? false;

  return (
    <Badge
      ref={ref}
      aria-expanded={isActive}
      color={isActive ? 'primary' : undefined}
      variant={isActive ? 'filled' : undefined}
      onClick={() => toggleSection(entityId, section)}
      title={`${isActive ? 'Hide' : 'Show'} ${label}`}>
      <CountText>{children ?? (abbreviate ? formatReadableNumber(count) : count)}</CountText>
      <ExpandIcon name="dock_to_bottom" size="xs" type="regular" />
    </Badge>
  );
};

export default forwardRef(ExpandedSectionCount);
