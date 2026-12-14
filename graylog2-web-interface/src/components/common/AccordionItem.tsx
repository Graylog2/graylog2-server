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
import { Accordion as MantineAccordion } from '@mantine/core';

import { HOVER_TRANSITION } from 'theme/constants';

import { toAccordionKey } from './Accordion';

const Item = styled(MantineAccordion.Item)(
  ({ theme }) => css`
    --item-border-color: ${theme.colors.misc.divider};
  `,
);

// The title row. It's transparent on the content background and gets the secondary gray background on hover, like
// light buttons.
const Control = styled(MantineAccordion.Control)(
  ({ theme }) => css`
    background-color: transparent;
    color: ${theme.colors.text.primary};
    font-size: ${theme.fonts.size.small};
    padding: 0 ${theme.spacings.sm};
    transition: background-color ${HOVER_TRANSITION};

    .mantine-Accordion-label {
      padding: ${theme.spacings.xs} 0;
    }

    .mantine-Accordion-chevron {
      color: ${theme.colors.text.secondary};
    }

    &:hover:not(:disabled) {
      background-color: ${theme.colors.componentBackgrounds.secondary.gray};
    }

    /* Disabled titles use the disabled text color instead of Mantine's lower opacity. */
    &:disabled {
      opacity: 1;
      color: ${theme.colors.text.disabled};

      .mantine-Accordion-chevron {
        color: ${theme.colors.text.disabled};
      }
    }
  `,
);

const Panel = styled(MantineAccordion.Panel)(
  ({ theme }) => css`
    color: ${theme.colors.text.primary};

    .mantine-Accordion-content {
      padding: ${theme.spacings.sm};
    }
  `,
);

// Without an id, the name is used as key, so it has to be a string.
type Props = React.PropsWithChildren<
  ({ name: string } | { id: string; name: React.ReactNode }) & {
    disabled?: boolean;
  }
>;

const AccordionItem = ({ children = undefined, disabled = false, ...item }: Props) => (
  <Item value={toAccordionKey('id' in item ? item.id : item.name)}>
    <Control disabled={disabled}>{item.name}</Control>
    <Panel>{children}</Panel>
  </Item>
);

export default AccordionItem;
