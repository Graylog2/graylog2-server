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
import { useContext, useEffect, useState } from 'react';
import styled, { css } from 'styled-components';
import { Collapse } from '@mantine/core';

import { ButtonToolbar } from 'components/bootstrap';
import SectionTabs from 'components/common/SectionTabs';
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

// Like HOVER_TRANSITION, see the Animations page of the design system.
const EXPAND_TRANSITION_DURATION = 250;

const Content = styled.div<{ $open: boolean }>(
  ({ theme, $open }) => css`
    position: sticky;
    left: 0;
    width: 100%;
    max-width: var(${scrollContainerWidthVar}, 100%);
    padding: ${theme.spacings.md};
    background-color: ${theme.colors.table.row.backgroundStriped};

    /* Scales with the height of the row, so the content grows and shrinks with the row. */
    transform: scaleY(${$open ? 1 : 0});
    transform-origin: top;

    /* Without a bottom margin on the last element, e.g. a paragraph, the space at the bottom matches the other sides. */
    > :last-child,
    > [role='tabpanel'] > :last-child {
      margin-bottom: 0;
    }
    transition: transform ${EXPAND_TRANSITION_DURATION}ms ease;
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

const SectionsContent = <Entity extends EntityBase>({
  activeSectionName,
  expandedSectionRenderers,
  entity,
  toggleSection,
}: {
  activeSectionName: string;
  expandedSectionRenderers: ExpandedSectionRenderers<Entity>;
  entity: Entity;
  toggleSection: (entityId: string, sectionName?: string) => void;
}) => {
  const activeSection = expandedSectionRenderers[activeSectionName];
  const sectionNames = getAvailableSectionNames(expandedSectionRenderers, entity);
  const actions = activeSection.actions?.(entity);
  const actionsToolbar = actions && <Actions>{actions}</Actions>;

  if (sectionNames.length > 1) {
    return (
      <>
        <Header>
          <SectionTabs
            items={sectionNames.map((sectionName) => ({
              value: sectionName,
              title: expandedSectionRenderers[sectionName].title,
            }))}
            value={activeSectionName}
            onChange={(sectionName) => toggleSection(entity.id, sectionName)}
          />
          {actionsToolbar}
        </Header>
        {/* Only the active section is rendered, so the others don't fetch their data in the background. */}
        <div role="tabpanel">{activeSection.content(entity)}</div>
      </>
    );
  }

  return (
    <>
      {activeSection.disableHeader !== true && (
        <Header>
          <h3>{activeSection.title}</h3>
          {actionsToolbar}
        </Header>
      )}
      {activeSection.content(entity)}
    </>
  );
};

const ExpandedSections = <Entity extends EntityBase>({
  expandedSectionRenderers,
  entity,
  visibleCellCount,
}: {
  expandedSectionRenderers: ExpandedSectionRenderers<Entity> | undefined;
  entity: Entity;
  visibleCellCount: number;
}) => {
  const { expandedSections, toggleSection } = useContext(ExpandedEntitiesSectionsContext);
  const expandedSectionName = expandedSections?.[entity.id]?.[0];
  // Keeps the last section rendered while the row collapses, so it can animate out before it's removed.
  const [activeSectionName, setActiveSectionName] = useState(expandedSectionName);
  // Set one frame after the row is added, so the row animates in, not only out.
  const [hasEntered, setHasEntered] = useState(false);
  const isOpen = !!expandedSectionName && hasEntered;

  if (expandedSectionName && expandedSectionName !== activeSectionName) {
    setActiveSectionName(expandedSectionName);
  }

  useEffect(() => {
    if (expandedSectionName) {
      const frame = requestAnimationFrame(() => setHasEntered(true));

      return () => cancelAnimationFrame(frame);
    }

    // Removes the row once it's collapsed. A timer instead of `onTransitionEnd`, which doesn't fire in background
    // tabs or tests.
    const timeout = setTimeout(() => {
      setActiveSectionName(undefined);
      setHasEntered(false);
    }, EXPAND_TRANSITION_DURATION);

    return () => clearTimeout(timeout);
  }, [expandedSectionName]);

  if (!activeSectionName || !expandedSectionRenderers?.[activeSectionName]) {
    return null;
  }

  // The row grows and shrinks with its content: Collapse animates its height, Content scales with it.
  // `keepMounted` collapses to height 0 instead of `display: none`, so the scale also animates when the row opens.
  return (
    <Container>
      <ContentCell colSpan={visibleCellCount}>
        <Collapse
          in={isOpen}
          keepMounted
          transitionDuration={EXPAND_TRANSITION_DURATION}
          transitionTimingFunction="ease">
          <Content $open={isOpen}>
            <SectionsContent
              activeSectionName={activeSectionName}
              expandedSectionRenderers={expandedSectionRenderers}
              entity={entity}
              toggleSection={toggleSection}
            />
          </Content>
        </Collapse>
      </ContentCell>
    </Container>
  );
};

export default ExpandedSections;
