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
import { Transition } from '@mantine/core';
import type { MantineTransition, TransitionProps } from '@mantine/core';
import styled, { css } from 'styled-components';

import { Button } from 'components/bootstrap';
import { IconButton } from 'components/common';

import { Token } from './shared';
import SpecGrid, { SpecCard, SpecPreview } from './SpecGrid';

// The names of Mantine's premade transitions. Mantine doesn't export their type on its own.
type MantineTransitionName = Extract<MantineTransition, string>;

// Examples of the Animations page. Mantine's Transition has no wrapper in components/common, so they use it directly.

export const TRANSITION_NAMES: Array<MantineTransitionName> = [
  'fade',
  'fade-up',
  'fade-down',
  'fade-left',
  'fade-right',
  'scale',
  'scale-y',
  'scale-x',
  'skew-up',
  'skew-down',
  'rotate-left',
  'rotate-right',
  'slide-down',
  'slide-up',
  'slide-left',
  'slide-right',
  'pop',
  'pop-top-left',
  'pop-top-right',
  'pop-bottom-left',
  'pop-bottom-right',
];

// A small card that stands in for the element that appears, e.g. a dropdown or a panel.
const DemoBox = styled.div(
  ({ theme }) => css`
    display: flex;
    align-items: center;
    justify-content: center;
    width: 160px;
    height: 72px;
    border: 1px solid ${theme.colors.border[1]};
    border-radius: var(--mantine-radius-md);
    background-color: ${theme.colors.global.contentBackground};
    box-shadow: var(--mantine-shadow-sm);
    color: ${theme.colors.text.primary};
  `,
);

const SmallDemoBox = styled(DemoBox)`
  width: 96px;
  height: 48px;
`;

// Keeps the space of the element while it's hidden, so the page doesn't jump.
const Stage = styled.div<{ $height: number }>(
  ({ theme, $height }) => css`
    display: flex;
    flex-direction: column;
    align-items: flex-start;
    gap: ${theme.spacings.md};

    > :last-child {
      min-height: ${$height}px;
    }
  `,
);

type PlaygroundProps = Omit<TransitionProps, 'mounted' | 'children'>;

/** The playground of the page: a button that shows and hides a card with the selected transition. */
export const TransitionPlayground = (props: PlaygroundProps) => {
  const [mounted, setMounted] = useState(true);

  return (
    <Stage $height={72}>
      <Button bsSize="small" onClick={() => setMounted((current) => !current)}>
        {mounted ? 'Hide' : 'Show'}
      </Button>
      <div>
        <Transition {...props} mounted={mounted}>
          {(styles) => <DemoBox style={styles}>Content</DemoBox>}
        </Transition>
      </div>
    </Stage>
  );
};

// The name of a transition, with its Play button on the right.
const CardHeader = styled.div`
  display: flex;
  align-items: center;
  justify-content: space-between;
  width: 100%;
`;

const TRANSITION_CARD_DURATION = 400;

// Play hides the box, then shows it again as soon as the exit transition ends, so the card shows both directions.
const TransitionCard = ({ name }: { name: MantineTransitionName }) => {
  const [mounted, setMounted] = useState(true);

  return (
    <SpecCard
      label={
        <CardHeader>
          <Token>{name}</Token>
          <IconButton
            name="play_arrow"
            title={`Play ${name}`}
            variant="light"
            size="sm"
            onClick={() => setMounted(false)}
          />
        </CardHeader>
      }
      preview={
        <SpecPreview $centered $height={96}>
          <Transition
            mounted={mounted}
            transition={name}
            duration={TRANSITION_CARD_DURATION}
            onExited={() => setMounted(true)}>
            {(styles) => <SmallDemoBox style={styles} />}
          </Transition>
        </SpecPreview>
      }
    />
  );
};

/** All premade transitions, each in a card with its own Play button. */
export const TransitionsSpec = () => (
  <SpecGrid minColumnWidth={180}>
    {TRANSITION_NAMES.map((name) => (
      <TransitionCard key={name} name={name} />
    ))}
  </SpecGrid>
);
