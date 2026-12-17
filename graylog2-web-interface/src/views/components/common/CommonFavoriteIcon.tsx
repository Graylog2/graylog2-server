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
import React from 'react';
import styled, { css } from 'styled-components';

import { Icon } from 'components/common';

const StyledIcon = styled(Icon)<{ $isFavorite: boolean }>(
  ({ theme, $isFavorite }) => css`
    color: ${$isFavorite ? theme.colors.variant.info : undefined};
    cursor: pointer;
  `,
);

type Props = {
  className?: string;
  onClick: () => void;
  title: string;
  isFavorite: boolean;
};

const CommonFavoriteIcon = ({ className = undefined, onClick, title, isFavorite }: Props) => (
  <StyledIcon
    size="md"
    className={className}
    onClick={onClick}
    title={title}
    $isFavorite={isFavorite}
    name="star"
    type={isFavorite ? 'solid' : 'regular'}
  />
);

export default CommonFavoriteIcon;
