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
import { Popover as MantinePopover } from '@mantine/core';
import styled, { css, useTheme } from 'styled-components';

import { borderColor } from 'theme/utils/borderStyles';

// Same panel as the Menu: border 2 outline, `sm` corner radius and `md` drop shadow.
const Popover = ({ radius = 'sm', shadow = 'md', ...props }: React.ComponentProps<typeof MantinePopover>) => {
  const theme = useTheme();

  const arrowBackground =
    !props.position || props.position.startsWith('bottom')
      ? theme.colors.variant.lightest.default
      : theme.colors.global.contentBackground;

  const styles = () => ({
    dropdown: {
      backgroundColor: theme.colors.global.contentBackground,
      ...borderColor(theme.colors.border[2]),
      padding: 0,
    },
    arrow: {
      ...borderColor(theme.colors.border[2]),
      backgroundColor: arrowBackground,
    },
  });

  return <MantinePopover styles={styles} zIndex={1060} radius={radius} shadow={shadow} {...props} />;
};

type DropdownProps = Omit<React.ComponentProps<typeof MantinePopover.Dropdown>, 'title'> & {
  title?: React.ReactNode;
};

const Children = styled.div(
  ({ theme }) => css`
    padding: ${theme.spacings.sm} ${theme.spacings.md};
  `,
);

const Title = styled.h4(
  ({ theme }) => css`
    background-color: ${theme.colors.variant.lightest.default};
    color: ${theme.colors.variant.darkest.default};
    padding: ${theme.spacings.sm} ${theme.spacings.md};
    font-size: ${theme.fonts.size.body};
    border-top-left-radius: inherit; /* Follows the rounded top corners of the dropdown. */
    border-top-right-radius: inherit;
  `,
);

const titleId = (id: string) => `${id}-title`;

const dropdownAriaLabelledby = (
  ariaLabelBy: string | undefined,
  id: string | undefined,
  title: React.ReactNode | undefined,
) => {
  if (ariaLabelBy) {
    return ariaLabelBy;
  }

  if (id && title) {
    return titleId(id);
  }

  return null;
};

const Dropdown = ({ title = undefined, children, ...rest }: DropdownProps) => (
  <MantinePopover.Dropdown aria-labelledby={dropdownAriaLabelledby(rest['aria-labelledby'], rest.id, title)} {...rest}>
    {title && <Title id={rest.id ? titleId(rest.id) : null}>{title}</Title>}

    <Children>{children}</Children>
  </MantinePopover.Dropdown>
);

Popover.Target = MantinePopover.Target;
Popover.Dropdown = Dropdown;

export default Popover;
