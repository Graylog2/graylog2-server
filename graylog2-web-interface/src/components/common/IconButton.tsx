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
import { forwardRef } from 'react';

import Icon from 'components/common/Icon';
import type { IconName, RotateProp, IconType } from 'components/common/Icon';
// Imported from the file, not the components/bootstrap index, since bootstrap's Modal uses IconButton.
import Button, { BUTTON_HEIGHTS, BUTTON_ICON_SIZES } from 'components/bootstrap/Button';
import type { StyleProps } from 'components/bootstrap/Button';
import type { ButtonVariant } from 'components/bootstrap/buttonVariantColors';
import Tooltip from 'components/common/Tooltip';
import sizeForMantine from 'theme/utils/sizeForMantine';
import type { BsSize } from 'components/bootstrap/types';

const Wrapper = styled(Button)<{ disabled: boolean; $squareSize: string | undefined }>(
  ({ theme, disabled, bsStyle, $squareSize }) => css`
    ${
      bsStyle === 'transparent' &&
      css`
        padding: 0 3px;
        color: ${disabled ? theme.colors.gray[90] : theme.colors.gray[60]};
      `
    }

    /* Luma icon buttons are square, as wide as the button is high. */
    ${
      $squareSize &&
      css`
        && {
          width: ${$squareSize};
          padding: 0;
        }
      `
    }
  `,
);

type Props = {
  focusable?: boolean;
  title: string;
  /** Stable accessible name, independent of the tooltip content. Defaults to `title`. */
  ariaLabel?: string;
  onClick?: (e: React.MouseEvent<HTMLButtonElement>) => void;
  className?: string;
  name: IconName;
  iconType?: IconType;
  disabled?: boolean;
  rotation?: RotateProp;
  'data-testid'?: string;
  size?: BsSize;
  bsStyle?: StyleProps;
  /**
   * Luma variant, like on Button: filled, light or outlined, plus subtle (icon only, tinted on hover). With a variant the button is square and the icon
   * takes the Button icon size. Without one, the button is transparent (the former default).
   */
  variant?: ButtonVariant;
  iconSize?: 'lg' | 'inherit';
  showTitle?: boolean;
  href?: string;
  target?: '_blank';
  rel?: 'noopener noreferrer';
  allowClickWhenDisabled?: boolean;
  showTooltip?: boolean;
};

const handleClick = (
  onClick: (e: React.MouseEvent<HTMLButtonElement>) => void | undefined,
  disabled: boolean,
  e: React.MouseEvent<HTMLButtonElement>,
) => {
  if (disabled) {
    return;
  }

  if (typeof onClick === 'function') {
    onClick(e);
  }
};

const StyledIcon = styled(Icon)`
  line-height: inherit;
`;

const IconButton = (
  {
    title,
    ariaLabel = undefined,
    onClick = undefined,
    focusable = true,
    className = undefined,
    disabled = false,
    iconType = undefined,
    bsStyle = undefined,
    variant = undefined,
    'data-testid': dataTestId = undefined,
    size = 'xs',
    showTitle = false,
    href = undefined,
    target = undefined,
    rel = undefined,
    allowClickWhenDisabled = false,
    showTooltip = true,
    ...rest
  }: Props,
  ref: React.ForwardedRef<HTMLButtonElement>,
) => {
  const isLuma = variant !== undefined;
  const style = bsStyle ?? (isLuma ? 'default' : 'transparent');
  const mantineSize = sizeForMantine(size);
  const iconStyle = isLuma ? { fontSize: `${BUTTON_ICON_SIZES[mantineSize]}px` } : undefined;

  const button = (
    <Wrapper
      ref={ref}
      tabIndex={focusable ? 0 : -1}
      data-testid={dataTestId}
      aria-label={ariaLabel ?? title}
      aria-disabled={disabled}
      onClick={(e) => handleClick(onClick, disabled, e)}
      className={className}
      type="button"
      bsSize={size}
      bsStyle={style}
      variant={variant}
      $squareSize={isLuma && !showTitle ? BUTTON_HEIGHTS[mantineSize] : undefined}
      href={href}
      target={target}
      rel={rel}
      allowClickWhenDisabled={allowClickWhenDisabled}
      disabled={disabled}>
      <StyledIcon type={iconType} size={style === 'transparent' ? 'xl' : mantineSize} style={iconStyle} {...rest} />
      {showTitle && ` ${title}`}
    </Wrapper>
  );

  if (!showTooltip || (showTitle && !disabled)) {
    return button;
  }

  return (
    <Tooltip label={title} position="top" openDelay={750}>
      {button}
    </Tooltip>
  );
};

export default forwardRef(IconButton);
