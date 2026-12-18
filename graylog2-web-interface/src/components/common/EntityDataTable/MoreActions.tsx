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
import { useState } from 'react';

import OverlayDropdown from 'components/common/OverlayDropdown';
import IconButton from 'components/common/IconButton';

import { MORE_ACTIONS_HOVER_TITLE } from './Constants';

type Props = React.PropsWithChildren<{
  disabled?: boolean;
}>;

// The last row action of an entity table: a light gray icon button that opens a menu with the remaining actions.
const MoreActions = ({ children = undefined, disabled = false }: Props) => {
  const [show, setShow] = useState(false);

  return (
    <OverlayDropdown
      show={show}
      // The wrapper of the button handles the click, so it also has to ignore clicks while disabled.
      onToggle={() => !disabled && setShow((cur) => !cur)}
      onClose={() => setShow(false)}
      toggleChild={
        <IconButton name="more_horiz" title={MORE_ACTIONS_HOVER_TITLE} variant="light" size="xs" disabled={disabled} />
      }>
      {children}
    </OverlayDropdown>
  );
};

export default MoreActions;
