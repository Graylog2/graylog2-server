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
import type { CSSProperties } from 'react';
import { Alert as MantineAlert, CloseButton as MantineCloseButton } from '@mantine/core';

import type { ColorVariant } from 'theme/sawmill';
import Icon from 'components/common/Icon';

type Props = {
  bsStyle?: ColorVariant;
  children: React.ReactNode;
  className?: string;
  compact?: boolean;
  onDismiss?: () => void;
  style?: CSSProperties;
  title?: React.ReactNode;
  noIcon?: boolean;
  /** Defaults to "alert". Use e.g. "note" for static content that screen readers shouldn't announce. */
  role?: React.AriaRole;
};

const CLOSE_BUTTON_SIZE = 20;

const StyledAlert = styled(MantineAlert)<{ $bsStyle: ColorVariant; $compact: boolean; $dismissible: boolean }>(
  ({ $bsStyle, $compact, $dismissible, theme }) => css`
    margin: ${theme.spacings.md} 0;
    ${
      $compact &&
      css`
        padding: 7px 10px;
      `
    }
    background-color: ${theme.colors.alerts[$bsStyle].background};
    border: 1px solid ${theme.colors.alerts[$bsStyle].border};

    /* The text, icon and close button use the text accent of the status, see theme.colors.alerts. */
    .mantine-Alert-message {
      color: ${theme.colors.alerts[$bsStyle].text};
      font-size: ${theme.fonts.size.body};
    }

    .mantine-Alert-title {
      font-size: ${theme.fonts.size.body};
      color: ${theme.colors.alerts[$bsStyle].text};
    }

    .mantine-Alert-icon,
    .mantine-CloseButton-root {
      color: ${theme.colors.alerts[$bsStyle].text};
    }

    /* The close button sits in the top right corner of the content, the body leaves room for it. */
    .mantine-Alert-wrapper {
      position: relative;
    }

    ${
      $dismissible &&
      css`
        .mantine-Alert-body {
          padding-right: calc(${CLOSE_BUTTON_SIZE}px + ${theme.spacings.sm});
        }
      `
    }
  `,
);

// Uses the close icon of our icon set instead of Mantine's own X.
// Its color is set by StyledAlert, like the icon's.
const CloseButton = styled(MantineCloseButton)`
  position: absolute;
  top: 0;
  right: 0;
`;

const iconNameForType = (bsStyle: ColorVariant) => {
  switch (bsStyle) {
    case 'warning':
      return 'warning';
    case 'danger':
      return 'error';
    case 'success':
      return 'check_circle';
    default:
      return 'info';
  }
};

const Alert = ({
  children,
  compact = false,
  bsStyle = 'default',
  title = undefined,
  style = undefined,
  className = undefined,
  onDismiss = undefined,
  noIcon = false,
  role = undefined,
}: Props) => {
  const displayCloseButton = typeof onDismiss === 'function';
  const iconName = iconNameForType(bsStyle);

  return (
    <StyledAlert
      $bsStyle={bsStyle}
      $compact={compact}
      className={className}
      color={bsStyle}
      radius="md"
      role={role}
      style={style}
      $dismissible={displayCloseButton}
      title={title}
      icon={noIcon ? null : <Icon name={iconName} type="regular" />}>
      {children}
      {displayCloseButton && (
        <CloseButton
          aria-label="Close alert"
          icon={<Icon name="close" />}
          onClick={onDismiss}
          size={CLOSE_BUTTON_SIZE}
          variant="transparent"
        />
      )}
    </StyledAlert>
  );
};

export default Alert;
