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

import { Alert } from 'components/bootstrap';
import { Accordion, AccordionItem } from 'components/common';
import { toAccordionKey } from 'components/common/Accordion';

import styles from './HelpPanel.css';

const StyledAccordion = styled(Accordion)(
  ({ theme }) => css`
    margin-bottom: ${theme.spacings.md};
  `,
);

type Props = React.PropsWithChildren<{
  className?: string;
  collapsible?: boolean;
  title: string;
  defaultExpanded?: boolean;
}>;

export const HelpPanel = ({
  children = undefined,
  className = '',
  collapsible = false,
  title,
  defaultExpanded = false,
}: Props) => {
  const classNames = `${styles.helpPanel} ${className}`;

  if (collapsible) {
    return (
      <StyledAccordion
        id={`help-${toAccordionKey(title)}`}
        className={classNames}
        defaultActiveKey={defaultExpanded ? title : undefined}>
        <AccordionItem name={title}>{children}</AccordionItem>
      </StyledAccordion>
    );
  }

  return (
    <Alert bsStyle="info" className={classNames} title={title}>
      {children}
    </Alert>
  );
};

export default HelpPanel;
