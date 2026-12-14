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

import Icon from 'components/common/Icon';
import VisuallyHidden from 'components/common/VisuallyHidden';

type Props = {
  active: boolean;
  className?: string;
};

// The icon is hidden from screen readers, like every Icon. The visually hidden text gives them the value instead.
const StatusIcon = ({ active, className = undefined }: Props, ref: React.ForwardedRef<HTMLSpanElement>) => {
  const label = active ? 'Yes' : 'No';

  return (
    <>
      <Icon
        ref={ref}
        name={active ? 'check_circle' : 'cancel'}
        bsStyle={active ? 'success' : undefined}
        className={className}
        title={label}
      />
      <VisuallyHidden>{label}</VisuallyHidden>
    </>
  );
};

export default React.forwardRef(StatusIcon);
