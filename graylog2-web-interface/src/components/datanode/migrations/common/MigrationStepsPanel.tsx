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

import { Accordion, AccordionItem } from 'components/common';
import type { MigrationState, MigrationStateItem } from 'components/datanode/Types';
import MigrationError from 'components/datanode/migrations/common/MigrationError';

import { MIGRATION_STATE } from '../../Constants';

type Props = {
  currentStep: MigrationState;
  sortedMigrationSteps: MigrationStateItem[];
  renderStepComponent: (step: MigrationStateItem, hideActions: boolean) => JSX.Element;
};

const MigrationStepsPanel = ({ currentStep, sortedMigrationSteps, renderStepComponent }: Props) => {
  const { state: activeStep } = currentStep;

  return (
    <Accordion id="migration-steps" activeKey={activeStep}>
      {sortedMigrationSteps.map((migrationStep, index) => (
        <AccordionItem
          key={migrationStep}
          id={migrationStep}
          name={
            <>
              {index + 1}. {MIGRATION_STATE[migrationStep].description}
            </>
          }>
          <MigrationError errorMessage={currentStep.error_message} />
          {renderStepComponent(migrationStep, migrationStep !== activeStep)}
        </AccordionItem>
      ))}
    </Accordion>
  );
};

export default MigrationStepsPanel;
