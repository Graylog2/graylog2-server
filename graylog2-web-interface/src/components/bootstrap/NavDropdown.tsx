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

import Menu from 'components/bootstrap/Menu';
import { NAV_ITEM_HEIGHT, NAV_ITEM_LINE_HEIGHT } from 'theme/constants';
import NavItemStateIndicator, {
  hoverIndicatorStyles,
  activeIndicatorStyles,
} from 'components/common/NavItemStateIndicator';
import zIndices from 'theme/z-indices';
import Icon from 'components/common/Icon';

const StyledMenuDropdown = styled(Menu.Dropdown)`
  z-index: ${zIndices.navigationDropdown} !important;
`;

const DropdownTrigger = styled.button<{ $active: boolean }>(
  ({ theme, $active }) => css`
    background: transparent;
    border: 0;
    padding: 0 15px;
    min-height: ${NAV_ITEM_HEIGHT};
    display: inline-flex;
    line-height: ${NAV_ITEM_LINE_HEIGHT};
    align-items: center;
    gap: ${theme.spacings.xs};

    &:hover,
    &:focus-visible {
      ${hoverIndicatorStyles(theme)}
      color: ${theme.colors.variant.darker.default};
      background-color: transparent;
    }

    ${$active ? activeIndicatorStyles(theme) : ''}
  `,
);

const NavItem = styled.li`
  display: inline-flex;
  align-items: center;
  min-height: ${NAV_ITEM_HEIGHT};
  padding: 0;
`;

type Props = {
  Badge?: React.ComponentType<{ text: string }>;
  title?: React.ReactNode;
  inactiveTitle?: string;
  noCaret?: boolean;
  hoverTitle?: string;
};

const NavDropdown = ({
  inactiveTitle = undefined,
  Badge = undefined,
  title = undefined,
  noCaret = false,
  children = undefined,
  hoverTitle = undefined,
}: React.PropsWithChildren<Props>) => {
  const isActive = inactiveTitle ? inactiveTitle !== title : undefined;

  return (
    <Menu>
      <NavItem>
        <Menu.Target>
          <DropdownTrigger $active={isActive} title={hoverTitle}>
            <NavItemStateIndicator>
              {Badge && typeof title === 'string' ? <Badge text={title} /> : title}
            </NavItemStateIndicator>{' '}
            {noCaret ? null : <Icon size="md" name="arrow_drop_down" />}
          </DropdownTrigger>
        </Menu.Target>
      </NavItem>
      <StyledMenuDropdown>{children}</StyledMenuDropdown>
    </Menu>
  );
};

/** @component */
export default NavDropdown;
