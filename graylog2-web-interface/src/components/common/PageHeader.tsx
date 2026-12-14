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
import { useRef } from 'react';
import upperFirst from 'lodash/upperFirst';
import styled, { css } from 'styled-components';

import { Badge, Col } from 'components/bootstrap';
import { IconButton, OverlayTrigger } from 'components/common';
import DocumentationLink from 'components/support/DocumentationLink';
import ContentHeadRow from 'components/common/ContentHeadRow';
import { useAssistantPageDescription } from 'components/assistant';
import useElementText from 'hooks/useElementText';

const Container = styled.div`
  display: flex;
  gap: 3px;
  flex-direction: column;
`;

const FlexRow = styled.div(
  ({ theme }) => css`
    display: flex;
    justify-content: space-between;
    align-items: center;
    gap: 5px;

    @media (max-width: ${theme.breakpoints.max.md}) {
      flex-wrap: wrap;
    }
  `,
);

const TitleRow = styled.div(
  ({ theme }) => css`
    display: flex;
    align-items: center;
    gap: ${theme.spacings.md};
  `,
);

const Title = styled.h1(
  ({ theme }) => css`
    display: flex;
    align-items: center;
    gap: ${theme.spacings.xs};
  `,
);

const LifecycleIndicatorContainer = styled.span`
  display: inline-flex;
  cursor: help;
`;

const TopRight = styled.div(
  ({ theme }) => css`
    display: flex;
    align-items: center;
    gap: ${theme.spacings.md};
  `,
);

const TopActions = styled.div<{ $hasMultipleChildren: boolean }>(
  ({ $hasMultipleChildren }) => css`
    display: flex;
    gap: 10px;
    align-items: ${$hasMultipleChildren ? 'center' : 'flex-start'};
  `,
);

const Actions = styled.div(
  ({ theme }) => css`
    display: flex !important;
    align-items: center;
    gap: ${theme.spacings.xs};

    .btn-toolbar {
      display: flex;
    }
  `,
);

const Description = styled.p`
  &&&& {
    margin-top: 0;
  }
`;

const LIFECYCLE_DEFAULT_MESSAGES = {
  experimental: 'This feature is new and should be considered experimental.',
  legacy: 'This feature has been discontinued and will be removed in a future version.',
};

const LifecycleIndicator = ({
  lifecycle,
  lifecycleMessage,
}: {
  lifecycle: 'experimental' | 'legacy' | undefined;
  lifecycleMessage: React.ReactNode | undefined;
}) => {
  if (lifecycle === undefined) {
    return null;
  }

  const label = upperFirst(lifecycle);
  const defaultMessage =
    lifecycle === 'experimental' ? LIFECYCLE_DEFAULT_MESSAGES.experimental : LIFECYCLE_DEFAULT_MESSAGES.legacy;

  return (
    <LifecycleIndicatorContainer>
      <OverlayTrigger placement="bottom" overlay={lifecycleMessage || defaultMessage}>
        <Badge color="primary" size="sm">
          {label}
        </Badge>
      </OverlayTrigger>
    </LifecycleIndicatorContainer>
  );
};

type Props = {
  title: React.ReactNode;
  children?: React.ReactElement | Array<React.ReactElement>;
  className?: string;
  actions?: React.ReactElement;
  topActions?: React.ReactElement;
  lifecycle?: 'experimental' | 'legacy';
  lifecycleMessage?: React.ReactNode;
  subpage?: boolean;
  documentationLink?: { title: string; path: string };
  /** Shows a back button to the left of the title, which calls this function. */
  onBack?: () => void;
};

/**
 * Component that renders a page header, with a title and some optional content.
 * This ensures all pages look and feel the same way across the product, so
 * please use it in your pages.
 */
const PageHeader = ({
  children = [],
  subpage = false,
  title,
  actions = undefined,
  topActions = undefined,
  lifecycle = undefined,
  lifecycleMessage = undefined,
  className = undefined,
  documentationLink = undefined,
  onBack = undefined,
}: Props) => {
  const topLevelClassNames = subpage ? '' : 'content';
  const descriptionRef = useRef<HTMLParagraphElement>(null);
  useAssistantPageDescription(useElementText(descriptionRef));

  return (
    <ContentHeadRow className={`${className ?? ''} ${topLevelClassNames}`}>
      <Col sm={12}>
        <Container>
          <FlexRow>
            <TitleRow>
              {onBack && <IconButton name="arrow_back" title="Back" variant="light" size="sm" onClick={onBack} />}
              <Title>
                {title}
                <LifecycleIndicator lifecycle={lifecycle} lifecycleMessage={lifecycleMessage} />
              </Title>
            </TitleRow>
            {(documentationLink || topActions || actions) && (
              <TopRight>
                {(documentationLink || topActions) && (
                  <TopActions $hasMultipleChildren={!!documentationLink && !!topActions}>
                    {documentationLink && (
                      <DocumentationLink text={documentationLink.title} page={documentationLink.path} displayIcon />
                    )}
                    {topActions}
                  </TopActions>
                )}
                {actions && <Actions>{actions}</Actions>}
              </TopRight>
            )}
          </FlexRow>

          {children && (
            <Description ref={descriptionRef} className="description no-bm">
              {children}
            </Description>
          )}
        </Container>
      </Col>
    </ContentHeadRow>
  );
};

export default PageHeader;
