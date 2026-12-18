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
import { Tooltip as MantineTooltip } from '@mantine/core';
import type { MantineShadow, MantineTheme } from '@mantine/core';
import { useTheme } from 'styled-components';

import { COLOR_SCHEME_LIGHT } from 'theme/constants';

type Props = React.ComponentProps<typeof MantineTooltip> & {
  shadow?: MantineShadow;
};

const Tooltip = ({ shadow = 'lg', ...props }: Props) => {
  const theme = useTheme();
  const isLightTheme = theme.mode === COLOR_SCHEME_LIGHT;
  const styles = (mantineTheme: MantineTheme) => {
    // Gray 5 in light mode, Gray 9 in dark mode.
    const backgroundColor = mantineTheme.colors.gray[isLightTheme ? 5 : 9];

    return {
      tooltip: {
        backgroundColor,
        color: theme.utils.readableColor(backgroundColor),
        fontWeight: 400,
        fontSize: theme.fonts.size.small,
        padding: `${theme.spacings.xs} ${theme.spacings.sm}`,
        borderRadius: '6px',
        boxShadow: `var(--mantine-shadow-${shadow})`,
      },
      arrow: {
        backgroundColor,
      },
    };
  };

  return (
    <MantineTooltip
      zIndex="var(--mantine-z-index-max)"
      styles={styles}
      events={{ hover: true, focus: true, touch: false }}
      {...props}
    />
  );
};

export default Tooltip;
