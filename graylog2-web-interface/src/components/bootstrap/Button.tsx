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
import { Button as MantineButton } from '@mantine/core';
import type { DefaultTheme } from 'styled-components';
import styled, { useTheme, css } from 'styled-components';

import Link from 'components/common/Link';
import Icon from 'components/common/Icon';
import type { IconName } from 'components/common/Icon/types';
import type { BsSize } from 'components/bootstrap/types';
import sizeForMantine from 'theme/utils/sizeForMantine';
import { HOVER_TRANSITION } from 'theme/constants';

import TrimmedText from './TrimmedText';
import buttonVariantColors from './buttonVariantColors';
import type { ButtonVariant, VariantColors } from './buttonVariantColors';

// Luma buttons come in three styles: default (gray), primary (blue) and danger (red). 'gray' is an alias of 'default'.
export type StyleProps = 'default' | 'primary' | 'danger' | 'gray' | 'link' | 'transparent';

const isLinkStyle = (style: StyleProps) => style === 'link';
const isTransparentStyle = (style: StyleProps) => style === 'transparent';
const hasNoBackground = (style: StyleProps) => isLinkStyle(style) || isTransparentStyle(style);
const mapStyle = (style: StyleProps) => (style === 'default' ? 'gray' : style);

const stylesProps = (style: StyleProps) => {
  switch (style) {
    case 'link':
      return { variant: 'subtle' };
    default:
      return {};
  }
};

// Fixed button heights per size. Other components that sit next to buttons, like the SegmentedControl, use them too.
// xs meets the WCAG 2.2 minimum target size of 24 × 24px.
export const BUTTON_HEIGHTS = {
  xs: '24px',
  sm: '29.4141px',
  md: '33.84px',
  lg: '43.1641px',
} as const;

// Icon sizes in px per button size, for the left and right icon.
export const BUTTON_ICON_SIZES = {
  xs: 14,
  sm: 16,
  md: 20,
  lg: 24,
} as const;

const buttonIcon = (name: IconName | undefined, size: BsSize) =>
  name ? <Icon name={name} style={{ fontSize: `${BUTTON_ICON_SIZES[sizeForMantine(size)]}px` }} /> : undefined;

const stylesForSize = (size: BsSize, bsStyle: StyleProps) => {
  if (isLinkStyle(bsStyle)) {
    return css`
      padding: 0;
      height: auto;
    `;
  }

  switch (size) {
    case 'xs':
    case 'xsmall':
      return css`
        height: ${BUTTON_HEIGHTS.xs};
        padding: 1px 5px;
      `;
    case 'sm':
    case 'small':
      return css`
        height: ${BUTTON_HEIGHTS.sm};
        padding: 5px 10px;
      `;
    case 'lg':
    case 'large':
      return css`
        height: ${BUTTON_HEIGHTS.lg};
        padding: 10px 16px;
      `;
    case 'medium':
    default:
      return css`
        height: ${BUTTON_HEIGHTS.md};
        padding: 6px 12px;
      `;
  }
};

// Disabled buttons use the disabled text color. Luma buttons use the disabled background and border of their variant.
const disabledStyles = (themeColors: DefaultTheme['colors'], style: StyleProps, luma: VariantColors | undefined) => {
  const background = hasNoBackground(style)
    ? 'transparent'
    : (luma?.disabledBackground ?? themeColors.componentBackgrounds.filled.disabled);

  return css`
    &:disabled,
    &[data-disabled] {
      pointer-events: all;
      color: ${themeColors.text.disabled};
      background-color: ${background};
      ${luma && `border-color: ${luma.disabledBorder};`}

      &:hover {
        color: ${themeColors.text.disabled};
        text-decoration: none;
      }
    }
  `;
};

const activeStyles = (themeColors: DefaultTheme['colors'], bsStyle: StyleProps) => {
  switch (bsStyle) {
    case 'danger':
    case 'primary':
    case 'transparent':
      return css`
        color: ${themeColors.text.primary};

        &:hover {
          color: ${themeColors.text.primary};
        }

        &:focus {
          color: ${themeColors.text.primary};
        }
      `;
    default:
      return '';
  }
};

// Other link styles are defined in e.g. the size specific function
const linkStyles = css`
  vertical-align: baseline;
  user-select: text;

  &:hover {
    background: transparent;
    text-decoration: underline;
  }

  .mantine-Button-label {
    word-break: break-word;
    white-space: normal;
    text-align: left;
  }
`;

// Other transparent styles are defined in e.g. the size specific function
const transparentStyles = css`
  &:hover {
    background: transparent;
  }
`;

const lumaStyles = (luma: VariantColors) => css`
  border: 1px solid ${luma.border};

  &:hover:not(:disabled, [data-disabled]) {
    background-color: ${luma.hoverBackground};
  }
`;

const textColor = (style: StyleProps, colors: DefaultTheme['colors']) => {
  switch (style) {
    case 'link':
      return colors.global.link;
    case 'transparent':
      return colors.text.primary;
    default:
      return colors.button[style].color;
  }
};

const StyledButton = styled(MantineButton)<{
  $bsStyle: StyleProps;
  $bsSize: BsSize;
  $variant: ButtonVariant;
  $active: boolean;
  $showOverflow: boolean;
}>(({ theme, $bsStyle, $bsSize, $variant, $active, $showOverflow = false }) => {
  const isLink = isLinkStyle($bsStyle);
  const isTransparent = isTransparentStyle($bsStyle);
  const luma = buttonVariantColors(theme.colors, $bsStyle, $variant);
  const color = luma?.text ?? textColor($bsStyle, theme.colors);

  return css`
    color: ${color};
    font-weight: 600;
    transition:
      background-color ${HOVER_TRANSITION},
      border-color ${HOVER_TRANSITION},
      color ${HOVER_TRANSITION};
    ${$showOverflow ? 'overflow: visible;' : null}

    ${disabledStyles(theme.colors, $bsStyle, luma)}
    ${stylesForSize($bsSize, $bsStyle)}

    &:hover {
      color: ${isLink ? theme.colors.global.linkHover : color};
      text-decoration: none;
    }

    &:focus {
      color: ${color};
      text-decoration: none;

      &:not(:focus-visible) {
        outline: none;
      }
    }

    ${$active && activeStyles(theme.colors, $bsStyle)}
    ${isLink && linkStyles}
    ${isTransparent && transparentStyles}
    ${luma && lumaStyles(luma)}

    .mantine-Button-label {
      gap: 0.25em;
      ${$showOverflow ? 'overflow: visible;' : null}
    }

    .mantine-Button-loader {
      visibility: hidden;
    }
  `;
});

type Props = React.PropsWithChildren<{
  active?: boolean;
  allowClickWhenDisabled?: boolean;
  'aria-label'?: string;
  'aria-disabled'?: boolean;
  /** For buttons with `role="tab"`. */
  'aria-selected'?: boolean;
  bsStyle?: StyleProps;
  /** Defaults to sm. */
  bsSize?: BsSize;
  className?: string;
  'data-testid'?: string;
  disabled?: boolean;
  form?: string;
  href?: string;
  id?: string;
  name?: string;
  onClick?: ((e: React.MouseEvent<HTMLButtonElement>) => void) | ((e: boolean) => void) | (() => void);
  onFocus?: (e: React.FocusEvent) => void;
  onBlur?: (e: React.FocusEvent) => void;
  onMouseEnter?: (e: React.MouseEvent) => void;
  onMouseLeave?: (e: React.MouseEvent) => void;
  onMouseMove?: (e: React.MouseEvent) => void;
  onPointerDown?: (e: React.PointerEvent) => void;
  onPointerEnter?: (e: React.PointerEvent) => void;
  rel?: 'noopener noreferrer';
  role?: string;
  showOverflow?: boolean;
  style?: React.ComponentProps<typeof StyledButton>['style'];
  tabIndex?: number;
  target?: '_blank';
  title?: string;
  type?: 'button' | 'reset' | 'submit';
  /** Luma variant of primary, default (gray) and danger buttons: filled, light or outlined. */
  variant?: ButtonVariant;
  /** Icon before the label. Its size follows the button size: 14px (xs), 16px (sm), 20px (md), 24px (lg). */
  leftIcon?: IconName;
  /** Icon after the label. Its size follows the button size: 14px (xs), 16px (sm), 20px (md), 24px (lg). */
  rightIcon?: IconName;
}>;

const Button = (
  {
    'aria-label': ariaLabel,
    'aria-disabled': ariaDisabled = undefined,
    'aria-selected': ariaSelected = undefined,
    allowClickWhenDisabled = false,
    bsStyle = 'default',
    bsSize = 'sm',
    className = undefined,
    'data-testid': dataTestId,
    id = undefined,
    onClick = undefined,
    onFocus = undefined,
    onBlur = undefined,
    onMouseEnter = undefined,
    onMouseLeave = undefined,
    onMouseMove = undefined,
    onPointerDown = undefined,
    onPointerEnter = undefined,
    disabled = false,
    href = undefined,
    title = undefined,
    form = undefined,
    target = undefined,
    type = undefined,
    rel = undefined,
    role = undefined,
    name = undefined,
    tabIndex = undefined,
    children = undefined,
    active = undefined,
    showOverflow = false,
    variant = 'filled',
    leftIcon = undefined,
    rightIcon = undefined,
  }: Props,
  ref: React.ForwardedRef<HTMLButtonElement>,
) => {
  const theme = useTheme();
  const style = mapStyle(bsStyle);
  const luma = buttonVariantColors(theme.colors, style, variant);
  const color = hasNoBackground(style) ? 'transparent' : (luma?.background ?? theme.colors.button[style].background);

  const sharedProps = {
    id,
    'aria-label': ariaLabel,
    'aria-disabled': ariaDisabled,
    'aria-selected': ariaSelected,
    onFocus,
    onBlur,
    onMouseEnter,
    onMouseLeave,
    onMouseMove,
    onPointerDown,
    onPointerEnter,
    className,
    ...stylesProps(style),
    $active: active,
    $bsStyle: style,
    $bsSize: bsSize,
    $variant: variant,
    variant: active ? 'outline' : 'filled',
    color,
    'data-testid': dataTestId,
    disabled: allowClickWhenDisabled ? false : disabled,
    'data-disabled': (allowClickWhenDisabled && disabled) || undefined,
    role,
    size: sizeForMantine(bsSize),
    radius: 'xxs',
    leftSection: buttonIcon(leftIcon, bsSize),
    rightSection: buttonIcon(rightIcon, bsSize),
    tabIndex,
    title,
    type,
    '$showOverflow': showOverflow,
  } as const;

  // Link buttons sit in running text, so they keep the regular line box to align with the text around them.
  const label = isLinkStyle(style) ? children : <TrimmedText>{children}</TrimmedText>;

  if (href) {
    return (
      <StyledButton
        ref={ref as unknown as React.Ref<HTMLAnchorElement>}
        component={Link}
        to={href}
        target={target}
        rel={rel}
        onClick={onClick as (e: React.MouseEvent<HTMLAnchorElement>) => void}
        {...sharedProps}>
        {label}
      </StyledButton>
    );
  }

  return (
    <StyledButton
      ref={ref}
      form={form}
      onClick={onClick as (e: React.MouseEvent<HTMLButtonElement>) => void}
      name={name}
      {...sharedProps}>
      {label}
    </StyledButton>
  );
};

const ForwardedButton = React.forwardRef(Button);
ForwardedButton.displayName = 'Button';

export default ForwardedButton;
