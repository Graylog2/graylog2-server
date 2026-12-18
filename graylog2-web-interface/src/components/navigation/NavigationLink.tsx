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
import React from 'react';
import styled, { css } from 'styled-components';

import { LinkContainer } from 'components/common';
import { NavItem, MenuItem } from 'components/bootstrap';

const DropdownOption = styled(MenuItem)(
  ({ theme }) => css`
    font-family: ${theme.fonts.family.navigation};
    font-size: ${theme.fonts.size.navigation};

    &:hover,
    &:focus {
      color: inherit;
      text-decoration: none;
    }
  `,
);

// We render a NavItem if topLevel is set to avoid errors when the NavigationLink is place in the navigation
// bar instead of a navigation drop-down menu.
type Props = {
  description: React.ReactNode;
  path: string;
  topLevel?: boolean;
  active?: boolean;
  Badge?: React.ComponentType<{ text: string }>;
};

const NavigationLink = ({ Badge = undefined, description, path, topLevel = false, active = false, ...rest }: Props) => {
  const title = Badge && typeof description === 'string' ? <Badge text={description} /> : description;

  return (
    <LinkContainer key={path} to={path} relativeActive {...rest}>
      {topLevel ? (
        <NavItem className={active ? 'active' : undefined}>{title}</NavItem>
      ) : (
        <DropdownOption>{title}</DropdownOption>
      )}
    </LinkContainer>
  );
};

export default NavigationLink;
