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

const markerStyles = css(
  ({ theme }) => css`
    color: ${theme.colors.variant.danger};
    margin-left: ${theme.spacings.xxs};
  `,
);

const Marker = styled.span`
  ${markerStyles}
`;

const RequiredMarker = () => <Marker aria-hidden="true">*</Marker>;

/*
 * A label text followed by the marker, used by Input for required fields. The marker is CSS content with empty
 * alternative text, so the label's text and accessible name stay the same. The field's required attribute already
 * tells assistive technology that it is required.
 */
export const RequiredLabel = styled.span`
  &::after {
    content: '*' / '';
    ${markerStyles}
  }
`;

export default RequiredMarker;
