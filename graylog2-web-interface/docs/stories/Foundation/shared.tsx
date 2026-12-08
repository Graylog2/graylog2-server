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
import React, { useState } from 'react';
import styled from 'styled-components';

import { dataTableColors, dividerColor } from './lumaTokens';

export const COL_WIDTH_STYLE = '200px';
export const COL_WIDTH_VARIABLE = '220px';
export const COL_WIDTH_SIZE = '140px';

const TokenWrapper = styled.span`
  position: relative;
  display: inline-block;
`;

const StyledToken = styled.code`
  font-family: ${({ theme }) => theme.fonts.family.monospace};
  font-size: ${({ theme }) => theme.fonts.size.small};
  color: ${({ theme }) => theme.colors.text.secondary};
  background: rgba(128, 128, 128, 0.12);
  padding: 1px ${({ theme }) => theme.spacings.xs};
  border-radius: 3px;
  cursor: pointer;
  user-select: none;

  &:hover {
    background: rgba(128, 128, 128, 0.22);
  }
`;

const CopiedHint = styled.span<{ $visible: boolean }>`
  position: absolute;
  bottom: calc(100% + 4px);
  left: 50%;
  transform: translateX(-50%);
  background: rgba(0, 0, 0, 0.75);
  color: #fff;
  font-size: 11px;
  padding: 2px ${({ theme }) => theme.spacings.xs};
  border-radius: 3px;
  white-space: nowrap;
  pointer-events: none;
  opacity: ${({ $visible }) => ($visible ? 1 : 0)};
  transition: opacity 0.2s;
`;

export const Token = ({ children }: { children: string }) => {
  const [copied, setCopied] = useState(false);

  const handleClick = () => {
    navigator.clipboard.writeText(children);
    setCopied(true);
    setTimeout(() => setCopied(false), 1500);
  };

  return (
    <TokenWrapper>
      <StyledToken onClick={handleClick} title="Click to copy">
        {children}
      </StyledToken>
      <CopiedHint $visible={copied}>Copied!</CopiedHint>
    </TokenWrapper>
  );
};

export const PxLabel = styled.span`
  font-family: ${({ theme }) => theme.fonts.family.monospace};
  font-size: ${({ theme }) => theme.fonts.size.small};
  color: ${({ theme }) => theme.colors.text.secondary};
`;

export const HexValue = styled.span`
  display: block;
  font-family: ${({ theme }) => theme.fonts.family.monospace};
  font-size: ${({ theme }) => theme.fonts.size.small};
  color: ${({ theme }) => theme.colors.text.secondary};
`;

// Checkerboard behind the color so semi-transparent colors are visible.
const StyledColorSwatch = styled.div<{ $color: string; $width: string; $height: string }>`
  flex-shrink: 0;
  width: ${({ $width }) => $width};
  height: ${({ $height }) => $height};
  border-radius: 4px;
  border: 1px solid ${({ theme }) => dividerColor(theme)};
  background:
    linear-gradient(${({ $color }) => $color}, ${({ $color }) => $color}),
    repeating-conic-gradient(#ccc 0% 25%, #fff 0% 50%) 0 0 / 8px 8px;
`;

type ColorSwatchProps = {
  color: string;
  width?: string;
  height?: string;
};

export const ColorSwatch = ({ color, width = '32px', height = '24px' }: ColorSwatchProps) => (
  <StyledColorSwatch $color={color} $width={width} $height={height} />
);

export const StoryContainer = styled.div`
  padding-bottom: ${({ theme }) => theme.spacings.xs};
`;

// ─── Foundation Table ──────────────────────────────────────────────────────

// In the DataTable colors, see dataTableColors, with the same rounded border as the other docs tables.
const StyledTable = styled.table<{ $striped: boolean }>`
  width: 100%;
  border-collapse: separate;
  border-spacing: 0;
  border: 1px solid ${({ theme }) => theme.colors.table.row.divider};
  border-radius: var(--mantine-radius-md);
  overflow: hidden;
  font-size: ${({ theme }) => theme.fonts.size.body};
  ${({ theme }) => dataTableColors(theme)}

  tbody tr:last-child td {
    border-bottom: none;
  }

  /* Like the striped Table: every even row uses the striped row background. */
  ${({ theme, $striped }) =>
    $striped &&
    `
    tbody tr:nth-of-type(even) {
      background-color: ${theme.colors.table.row.backgroundStriped};
    }
  `}
`;

const Th = styled.th<{ $width?: string }>`
  text-align: left;
  padding: ${({ theme }) => `${theme.spacings.xs} ${theme.spacings.sm}`};
  font-size: ${({ theme }) => theme.fonts.size.small};
  font-weight: 600;
  text-transform: uppercase;
  letter-spacing: 0.07em;
  color: ${({ theme }) => theme.colors.text.secondary};
  border-bottom: 1px solid;
  ${({ $width }) => $width && `width: ${$width};`}
`;

const Td = styled.td`
  padding: ${({ theme }) => theme.spacings.sm};
  vertical-align: top;
  border-bottom: 1px solid;
  line-height: 1.5;
`;

type Column<Row> = {
  header: string;
  width?: string;
  render: (row: Row) => React.ReactNode;
};

type FoundationTableProps<Row> = {
  columns: Column<Row>[];
  rows: Row[];
  keyBy: (row: Row) => string;
  striped?: boolean;
};

export function FoundationTable<Row>({ columns, rows, keyBy, striped = false }: FoundationTableProps<Row>) {
  return (
    <StyledTable $striped={striped}>
      <thead>
        <tr>
          {columns.map((col) => (
            <Th key={col.header} $width={col.width}>
              {col.header}
            </Th>
          ))}
        </tr>
      </thead>
      <tbody>
        {rows.map((row) => (
          <tr key={keyBy(row)}>
            {columns.map((col) => (
              <Td key={col.header}>{col.render(row)}</Td>
            ))}
          </tr>
        ))}
      </tbody>
    </StyledTable>
  );
}
