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
import { useContext, useEffect } from 'react';
import styled, { css } from 'styled-components';

import { ButtonToolbar, Tabs } from 'components/bootstrap';
import { CELL_PADDING_HORIZONTAL, CELL_PADDING_VERTICAL } from 'components/common/EntityDataTable/Constants';
import { scrollContainerWidthVar } from 'components/common/EntityDataTable/CSSVariables';

import type { EntityBase, ExpandedSectionRenderers } from './types';
import ExpandedEntitiesSectionsContext from './contexts/ExpandedSectionsContext';
import getAvailableSectionNames from './getAvailableSectionNames';

const Container = styled.tr(
  ({ theme }) => css`
    &&&& {
      background-color: ${theme.colors.global.contentBackground};
    }
  `,
);

const ContentCell = styled.td`
  && {
    padding: 0;
    border-top-color: ${({ theme }) => theme.colors.table.row.backgroundStriped} !important;
  }
`;

const Content = styled.div(
  ({ theme }) => css`
    position: sticky;
    left: 0;
    width: 100%;
    max-width: var(${scrollContainerWidthVar}, 100%);
    padding: ${CELL_PADDING_VERTICAL}px ${CELL_PADDING_HORIZONTAL}px ${theme.spacings.md} ${theme.spacings.lg};
    background-color: ${theme.colors.table.row.backgroundStriped};
  `,
);

const Header = styled.div(
  ({ theme }) => css`
    display: flex;

    /* Moves the actions below the tabs, instead of squeezing both, when they don't fit next to each other. */
    flex-wrap: wrap;
    justify-content: space-between;
    align-items: center;
    gap: ${theme.spacings.sm};
    margin-bottom: ${theme.spacings.sm};
  `,
);

const Actions = styled(ButtonToolbar)`
  display: flex;
  align-items: center;
`;

const SectionPanel = styled(Tabs.Panel)`
  padding: 0;
`;

const ExpandedSections = <Entity extends EntityBase>({
  expandedSectionRenderers,
  entity,
  visibleCellCount,
}: {
  expandedSectionRenderers: ExpandedSectionRenderers<Entity> | undefined;
  entity: Entity;
  visibleCellCount: number;
}) => {
  const { expandedSections, toggleSection, collapseSection } = useContext(ExpandedEntitiesSectionsContext);
  const activeSectionName = expandedSections?.[entity.id]?.[0];
  const sectionNames = activeSectionName ? getAvailableSectionNames(expandedSectionRenderers, entity) : [];
  const isActiveSectionAvailable = sectionNames.includes(activeSectionName);

  useEffect(() => {
    if (activeSectionName && !isActiveSectionAvailable) {
      collapseSection(entity.id, activeSectionName);
    }
  }, [activeSectionName, collapseSection, entity.id, isActiveSectionAvailable]);

  if (!isActiveSectionAvailable) {
    return null;
  }

  const activeSection = expandedSectionRenderers[activeSectionName];
  const hasMultipleSections = sectionNames.length > 1;
  const actions = activeSection.actions?.(entity);

  const actionsToolbar = actions && <Actions>{actions}</Actions>;

  return (
    <Container>
      <ContentCell colSpan={visibleCellCount}>
        <Content>
          {hasMultipleSections ? (
            // Inactive sections stay unmounted, so they don't fetch their data in the background.
            <Tabs
              keepMounted={false}
              value={activeSectionName}
              onChange={(sectionName) => {
                // Mantine also reports clicks on the active tab, which would collapse the row.
                if (sectionName && sectionName !== activeSectionName) {
                  toggleSection(entity.id, sectionName);
                }
              }}>
              <Header>
                <Tabs.List>
                  {sectionNames.map((sectionName) => (
                    <Tabs.Tab key={sectionName} value={sectionName}>
                      {expandedSectionRenderers[sectionName].title}
                    </Tabs.Tab>
                  ))}
                </Tabs.List>
                {actionsToolbar}
              </Header>
              {sectionNames.map((sectionName) => (
                <SectionPanel key={sectionName} value={sectionName}>
                  {expandedSectionRenderers[sectionName].content(entity)}
                </SectionPanel>
              ))}
            </Tabs>
          ) : (
            <>
              {activeSection.disableHeader !== true && (
                <Header>
                  <h3>{activeSection.title}</h3>
                  {actionsToolbar}
                </Header>
              )}
              {activeSection.content(entity)}
            </>
          )}
        </Content>
      </ContentCell>
    </Container>
  );
};

export default ExpandedSections;
