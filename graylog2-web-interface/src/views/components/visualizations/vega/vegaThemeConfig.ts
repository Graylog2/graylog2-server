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
import type { DefaultTheme } from 'styled-components';
import type { Config } from 'vega';

const vegaThemeConfig = (theme: DefaultTheme): Config => {
  const textColor = theme.colors.text.primary;
  const lineColor = theme.colors.text.secondary;
  const font = theme.fonts.family.body;

  return {
    background: 'transparent',
    title: { color: textColor, font },
    text: { fill: textColor, font },
    axis: {
      labelColor: textColor,
      labelFont: font,
      titleColor: textColor,
      titleFont: font,
      domainColor: lineColor,
      tickColor: lineColor,
      gridColor: theme.colors.charts.lines,
    },
    legend: { labelColor: textColor, labelFont: font, titleColor: textColor, titleFont: font },
  };
};

export default vegaThemeConfig;
