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
import { useState, useContext } from 'react';

import type { WizardSubmitPayload } from 'logic/authentication/directoryServices/types';
import { Accordion, AccordionItem } from 'components/common';

import { STEP_KEY as SERVER_CONFIG_KEY } from './ServerConfigStep';
import { STEP_KEY as USER_SYNC_KEY } from './UserSyncStep';
import type { WizardFormValues } from './BackendWizardContext';
import BackendWizardContext from './BackendWizardContext';
import ServerConnectionTest from './ServerConnectionTest';
import UserLoginTest from './UserLoginTest';

type Props = {
  prepareSubmitPayload: (fromValues: WizardFormValues | null | undefined) => WizardSubmitPayload;
};

const Sidebar = ({ prepareSubmitPayload }: Props) => {
  const { activeStepKey } = useContext(BackendWizardContext);
  const [activeKey, setActiveKey] = useState<string | null>(activeStepKey);
  const [prevActiveStepKey, setPrevActiveStepKey] = useState(activeStepKey);

  if (activeStepKey !== prevActiveStepKey) {
    setPrevActiveStepKey(activeStepKey);
    setActiveKey(activeStepKey);
  }

  return (
    <Accordion activeKey={activeKey} id="sidebar-server-response" onSelect={setActiveKey}>
      <AccordionItem id={SERVER_CONFIG_KEY} name="Server Connection Check">
        <ServerConnectionTest prepareSubmitPayload={prepareSubmitPayload} />
      </AccordionItem>
      <AccordionItem id={USER_SYNC_KEY} name="User Login Test">
        <UserLoginTest prepareSubmitPayload={prepareSubmitPayload} />
      </AccordionItem>
    </Accordion>
  );
};

export default Sidebar;
