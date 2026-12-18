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
import styled, { css } from 'styled-components';

import StatCard from 'components/common/StatCard/StatCard';

import { Token } from '../../Foundation/shared';
import SpecGrid, { SpecCard, SpecPreview } from '../../Foundation/SpecGrid';

// Spec grids of the StatCard page, see Foundation/SpecGrid.tsx.

const noop = () => {};

const preview = (card: React.ReactNode) => (
  <SpecPreview $centered $height={150}>
    {card}
  </SpecPreview>
);

export const StatCardVariantsSpec = () => (
  <SpecGrid minColumnWidth={200}>
    <SpecCard
      label={<Token>default</Token>}
      preview={preview(<StatCard label="Instances" value={128} />)}
      title="Default"
      meta="No border accent">
      A count without a status, e.g. the total of something.
    </SpecCard>
    <SpecCard
      label={<Token>success</Token>}
      preview={preview(<StatCard label="Online" value={120} variant="success" />)}
      title="Success"
      meta="variant.success">
      A count of things that are healthy or done.
    </SpecCard>
    <SpecCard
      label={<Token>warning</Token>}
      preview={preview(<StatCard label="Offline" value={8} variant="warning" />)}
      title="Warning"
      meta="variant.warning">
      A count that may need attention.
    </SpecCard>
    <SpecCard
      label={<Token>danger</Token>}
      preview={preview(<StatCard label="Failed" value={3} variant="danger" />)}
      title="Danger"
      meta="variant.danger">
      A count of errors or failures.
    </SpecCard>
    <SpecCard
      label={<Token>primary</Token>}
      preview={preview(<StatCard label="Fleets" value={6} variant="primary" />)}
      title="Primary"
      meta="variant.primary">
      Highlights one count without a status meaning.
    </SpecCard>
  </SpecGrid>
);

export const StatCardPartsSpec = () => (
  <SpecGrid minColumnWidth={200}>
    <SpecCard
      label={<Token>subValue</Token>}
      preview={preview(<StatCard label="Tokens used" value="1.2M" subValue="of 2M this month" />)}
      title="Sub-value">
      Context for the value, e.g. the limit or the time range.
    </SpecCard>
    <SpecCard
      label={<Token>helpText</Token>}
      preview={preview(
        <StatCard label="Instances" value={128} helpText="Running Collector processes across all fleets." />,
      )}
      title="Help text">
      Explains what is counted, behind the help icon in the top-right corner.
    </SpecCard>
    <SpecCard
      label={<Token>onClick</Token>}
      preview={preview(<StatCard label="Offline" value={8} variant="warning" onClick={noop} />)}
      title="Clickable">
      Opens the list behind the count, e.g. the offline instances. Shows a hover state and works with the keyboard.
    </SpecCard>
  </SpecGrid>
);

// Like the stats row of the Collectors overview: the cards wrap and keep a theme.spacings.md gap.
const Row = styled.div(
  ({ theme }) => css`
    display: flex;
    flex-wrap: wrap;
    gap: ${theme.spacings.md};
  `,
);

export const StatCardRow = () => (
  <Row>
    <StatCard label="Instances" value={128} helpText="Running Collector processes across all fleets." onClick={noop} />
    <StatCard label="Online" value={120} variant="success" onClick={noop} />
    <StatCard label="Offline" value={8} variant="warning" onClick={noop} />
    <StatCard label="Fleets" value={6} onClick={noop} />
  </Row>
);
