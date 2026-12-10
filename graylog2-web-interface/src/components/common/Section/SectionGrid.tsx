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
import styled, { css } from 'styled-components';

const SectionGrid = styled.div<{ $columns?: string }>(
  ({ $columns, theme }) => css`
    display: grid;
    grid-template-columns: ${$columns ?? '1fr 1fr'};
    column-gap: 40px;

    @media (max-width: ${theme.breakpoints.max.md}) {
      grid-template-columns: 1fr;
    }

    /* Also collapses inside a narrow \`container-type\` ancestor, e.g. next to an open sidebar. */
    @container (max-width: ${theme.breakpoints.max.md}) {
      grid-template-columns: 1fr;
    }
  `,
);

export default SectionGrid;
