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
import { useCallback, useState } from 'react';

import type { ActionHandlerArguments } from 'views/components/actions/ActionHandler';
import OverlayDropdown from 'components/common/OverlayDropdown';
import useOverflowingComponents from 'views/hooks/useOverflowingComponents';
import Icon from 'components/common/Icon';

import ActionDropdown from './ActionDropdown';

type Props = {
  children: React.ReactNode;
  className?: string;
  element: React.ComponentType<{ active: boolean }>;
  handlerArgs: ActionHandlerArguments;
  menuContainer: HTMLElement | undefined | null;
  type: 'field' | 'value';
};

const Action = ({ type, handlerArgs, menuContainer, element: Element, children, className = undefined }: Props) => {
  const [open, setOpen] = useState(false);
  const { overflowingComponents, setOverflowingComponents, isFromContext } = useOverflowingComponents();
  const _onMenuClose = useCallback(() => setOpen(false), []);
  const _onMenuToggle = useCallback(() => setOpen(!open), [open]);
  const overflowingComponentsValues: Array<React.ReactNode> = Object.values(overflowingComponents);
  const element = (
    <>
      <Element active={open} />
      <Icon name="arrow_drop_down" className="caret" />
    </>
  );

  return (
    <>
      <OverlayDropdown
        show={open}
        className={className}
        toggleChild={element}
        placement="right"
        onToggle={_onMenuToggle}
        onClose={_onMenuClose}
        menuContainer={menuContainer}>
        <ActionDropdown
          handlerArgs={handlerArgs}
          type={type}
          setOverflowingComponents={setOverflowingComponents}
          onMenuToggle={_onMenuToggle}
          overflowingComponents={overflowingComponents}>
          {children}
        </ActionDropdown>
      </OverlayDropdown>
      {!isFromContext && overflowingComponentsValues}
    </>
  );
};

export default Action;
