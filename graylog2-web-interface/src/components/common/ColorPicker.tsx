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
import { ColorSwatch } from '@mantine/core';
import styled, { css, useTheme } from 'styled-components';

import Icon from 'components/common/Icon';
import DEFAULT_SWATCH_COLORS from 'components/common/color-picker/defaultSwatchColors';

const Container = styled.div(
  ({ theme }) => css`
    display: flex;
    flex-wrap: wrap;
    gap: ${theme.spacings.sm};
    width: 240px;
    max-height: 300px;
    overflow-y: auto;
  `,
);

const Group = styled.div`
  display: flex;
  flex-direction: column;
`;

const Swatch = styled(ColorSwatch)`
  cursor: pointer;
`;

type Props = {
  color?: string;
  colors?: Array<Array<string>>;
  onChange: (color: string, event: React.MouseEvent<HTMLButtonElement>) => void;
};

/**
 * Color picker component that let the user select a color from a list of colors grouped by hue.
 */
const ColorPicker = ({ color = undefined, colors = DEFAULT_SWATCH_COLORS, onChange }: Props) => {
  const theme = useTheme();
  const selectedColor = color?.toLowerCase();

  return (
    <Container>
      {colors.map((group) => (
        <Group key={group.join()}>
          {group.map((swatchColor) => {
            const normalizedColor = swatchColor.toLowerCase();

            return (
              <Swatch
                key={normalizedColor}
                component="button"
                type="button"
                title={normalizedColor}
                aria-pressed={normalizedColor === selectedColor}
                color={normalizedColor}
                radius={0}
                w={40}
                h={24}
                withShadow={false}
                onClick={(event: React.MouseEvent<HTMLButtonElement>) => onChange(normalizedColor, event)}>
                {normalizedColor === selectedColor && (
                  <Icon name="check" style={{ color: theme.utils.readableColor(normalizedColor) }} />
                )}
              </Swatch>
            );
          })}
        </Group>
      ))}
    </Container>
  );
};

export default ColorPicker;
