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
import type { PropsWithChildren } from 'react';
import React from 'react';
import { Menu as MantineMenu, type MenuProps } from '@mantine/core';
import styled, { css } from 'styled-components';

import zIndices from 'theme/z-indices';

import menuItemStyles from './menuitem/menuItemStyles';

type Props = PropsWithChildren<{
  closeOnItemClick?: boolean;
  keepMounted?: boolean;
  offset?: MenuProps['offset'];
  onChange?: (isOpen: boolean) => void;
  onClose?: () => void;
  opened?: boolean;
  portalProps?: { target: HTMLElement };
  position?: MenuProps['position'];
  radius?: MenuProps['radius'];
  shadow?: MenuProps['shadow'];
  width?: number;
  withinPortal?: boolean;
  zIndex?: number;
}>;

const Menu = ({
  children = undefined,
  closeOnItemClick = true,
  keepMounted = undefined,
  offset = undefined,
  onChange = undefined,
  onClose = undefined,
  opened = undefined,
  portalProps = undefined,
  position = undefined,
  radius = 'sm',
  shadow = 'md',
  width = undefined,
  withinPortal = false,
  zIndex = zIndices.dropdownMenu,
}: Props) => (
  <MantineMenu
    closeOnItemClick={closeOnItemClick}
    onClose={onClose}
    shadow={shadow}
    opened={opened}
    onChange={onChange}
    portalProps={portalProps}
    width={width}
    position={position}
    radius={radius}
    withinPortal={withinPortal}
    keepMounted={keepMounted}
    offset={offset}
    zIndex={zIndex}>
    {children}
  </MantineMenu>
);

const StyledMenuLabel = styled(MantineMenu.Label)(
  ({ theme }) => css`
    font-family: var(--mantine-font-family); /* Same font as the items, also inside the navigation bar. */
    font-size: ${theme.fonts.size.small};
    font-weight: 600;
    color: ${theme.colors.text.secondary};
  `,
);

Menu.Target = MantineMenu.Target;

Menu.Dropdown = styled(MantineMenu.Dropdown)(
  ({ theme }) => css`
    && {
      background-color: ${theme.colors.global.contentBackground};
      border: 1px solid ${theme.colors.border[2]};
    }
  `,
);

Menu.Label = StyledMenuLabel;

const StyledMenuSubDropdown = styled(MantineMenu.Sub.Dropdown)(
  ({ theme }) => css`
    && {
      background-color: ${theme.colors.global.contentBackground};
      border: 1px solid ${theme.colors.border[2]};
    }
  `,
);

const StyledMenuSubItem = styled(MantineMenu.Sub.Item)(({ theme }) => menuItemStyles(theme));

const MenuSub = ({ children = undefined }: PropsWithChildren<{}>) => <MantineMenu.Sub>{children}</MantineMenu.Sub>;

MenuSub.Target = MantineMenu.Sub.Target;
MenuSub.Dropdown = StyledMenuSubDropdown;
MenuSub.Item = StyledMenuSubItem;

Menu.Sub = MenuSub;

export default Menu;
