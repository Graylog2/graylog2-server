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
import React, { useState } from 'react';
import styled, { css } from 'styled-components';

import { Accordion, AccordionItem } from 'components/common';
import type { MigrationState, MigrationStateItem } from 'components/datanode/Types';
import MigrationError from 'components/datanode/migrations/common/MigrationError';

import { MIGRATION_STATE } from '../../Constants';

const ReadOnlyStep = styled.div(
  ({ theme }) => css`
    pointer-events: none;
    background-color: ${theme.colors.global.navigationBoxShadow};
  `,
);

type Props = {
  currentStep: MigrationState;
  sortedMigrationSteps: MigrationStateItem[];
  renderStepComponent: (step: MigrationStateItem, hideActions: boolean) => React.JSX.Element;
};

const MigrationStepsPanel = ({ currentStep, sortedMigrationSteps, renderStepComponent }: Props) => {
  const { state: activeStep } = currentStep;
  const activeStepIndex = sortedMigrationSteps.indexOf(activeStep);
  const [openStep, setOpenStep] = useState<string>(activeStep);
  const [prevActiveStep, setPrevActiveStep] = useState(activeStep);

  if (activeStep !== prevActiveStep) {
    setPrevActiveStep(activeStep);
    setOpenStep(activeStep);
  }

  // Closing an earlier step shows the current step again, it can't be collapsed itself.
  const onSelect = (step: string | null) => setOpenStep(step ?? activeStep);

  return (
    <Accordion id="migration-steps" activeKey={openStep} onSelect={onSelect}>
      {sortedMigrationSteps.map((migrationStep, index) => {
        const isCurrentStep = migrationStep === activeStep;
        const content = (
          <>
            <MigrationError errorMessage={currentStep.error_message} />
            {renderStepComponent(migrationStep, !isCurrentStep)}
          </>
        );

        return (
          <AccordionItem
            key={migrationStep}
            id={migrationStep}
            disabled={index > activeStepIndex}
            name={
              <>
                {index + 1}. {MIGRATION_STATE[migrationStep].description}
              </>
            }>
            {isCurrentStep ? content : <ReadOnlyStep>{content}</ReadOnlyStep>}
          </AccordionItem>
        );
      })}
    </Accordion>
  );
};

export default MigrationStepsPanel;
