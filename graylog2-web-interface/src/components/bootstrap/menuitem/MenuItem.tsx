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
import { useCallback } from 'react';
import styled, { css } from 'styled-components';
import { Menu as MantineMenu } from '@mantine/core';

import Link from 'components/common/Link';
import Icon from 'components/common/Icon';

import Menu from '../Menu';

const StyledMenuItem = styled(MantineMenu.Item)(
  ({ theme }) => css`
    color: ${theme.colors.text.primary};
    font-size: ${theme.fonts.size.body};
    white-space: nowrap;

    &:hover,
    &:focus {
      text-decoration: none;
      color: inherit;
      background-color: ${theme.utils.colorLevel(theme.colors.global.contentBackground, 10)};
    }
  `,
);

const StyledMenuDivider = styled(MantineMenu.Divider)(
  ({ theme }) => css`
    border-color: ${theme.colors.variant.lighter.default};
  `,
);

type Callback<T> = T extends undefined ? () => void : (eventKey: T) => void;

type Props<T = undefined> = React.PropsWithChildren<{
  active?: boolean;
  className?: string;
  component?: 'a';
  'data-tab-id'?: string;
  disabled?: boolean;
  divider?: boolean;
  eventKey?: T;
  header?: boolean;
  href?: string;
  icon?: React.ComponentProps<typeof Icon>['name'];
  id?: string;
  onClick?: Callback<T>;
  onSelect?: Callback<T>;
  rel?: 'noopener noreferrer';
  target?: '_blank';
  title?: string;
  closeMenuOnClick?: boolean;
}>;

const CustomMenuItem = <T,>({
  children = undefined,
  className = undefined,
  disabled = false,
  divider = false,
  eventKey = undefined,
  header = false,
  href = undefined,
  icon = undefined,
  id = undefined,
  onClick = undefined,
  onSelect = undefined,
  rel = undefined,
  target = undefined,
  title = undefined,
  'data-tab-id': dataTabId = undefined,
  component = undefined,
  closeMenuOnClick = undefined,
}: Props<T>) => {
  const callback = onClick ?? onSelect;
  const _onClick = useCallback(() => callback?.(eventKey), [callback, eventKey]);

  if (divider) {
    return <StyledMenuDivider role="separator" className={className} id={id} />;
  }

  if (header) {
    return (
      <Menu.Label role="heading" className={className} id={id}>
        {children}
      </Menu.Label>
    );
  }

  const sharedProps = {
    className,
    'data-tab-id': dataTabId,
    disabled,
    leftSection: icon ? <Icon size="md" name={icon} /> : null,
    id,
    onClick: _onClick,
    title,
    closeMenuOnClick,
  } satisfies Partial<React.ComponentProps<typeof MantineMenu.Item>>;

  if (href && component === 'a') {
    return (
      <StyledMenuItem
        component="a"
        href={href}
        rel={rel ?? (target === '_blank' ? 'noopener noreferrer' : undefined)}
        target={target}
        {...sharedProps}>
        {children}
      </StyledMenuItem>
    );
  }

  if (href) {
    return (
      <StyledMenuItem component={Link} to={href} rel={rel} target={target} {...sharedProps}>
        {children}
      </StyledMenuItem>
    );
  }

  return (
    <StyledMenuItem component={component} {...sharedProps}>
      {children}
    </StyledMenuItem>
  );
};

/** @component */
export default CustomMenuItem;
