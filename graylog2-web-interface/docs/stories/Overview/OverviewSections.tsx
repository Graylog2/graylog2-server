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

import { HOVER_TRANSITION } from 'theme/constants';

import brainSvg from './illustrations/brain.svg?raw';
import rocketSvg from './illustrations/rocket.svg?raw';
import sproutSvg from './illustrations/sprout.svg?raw';
import stopwatchSvg from './illustrations/stopwatch.svg?raw';

import SpecGrid, { SpecCard, SpecPreview } from '../Foundation/SpecGrid';

const svgDataUri = (svg: string) => `data:image/svg+xml;charset=utf-8,${encodeURIComponent(svg)}`;

export const FIGMA_URL =
  'https://www.figma.com/design/jUS7fvYlxUKgKZZQLBbh36/Graylog-Luma-Design-System?node-id=130-182&t=uuEzPIiAZOOaOHpd-1';

/* Links to other sites open in a new tab. They use the theme's link colors, also once visited. */

const Link = styled.a(
  ({ theme }) => css`
    color: ${theme.colors.global.link};
    text-decoration: underline;
    transition: color ${HOVER_TRANSITION};

    &:visited {
      color: ${theme.colors.global.link};
    }

    &:hover,
    &:focus {
      color: ${theme.colors.global.linkHover};
    }
  `,
);

type ExternalLinkProps = React.PropsWithChildren<{
  href: string;
}>;

export const ExternalLink = ({ href, children = null }: ExternalLinkProps) => (
  <Link href={href} target="_blank" rel="noopener noreferrer">
    {children}
  </Link>
);

/* Objectives & Benefits and Our Principles use the card grid of the other docs pages. */

const BenefitsLabel = styled.strong(
  ({ theme }) => css`
    display: block;
    margin-top: ${theme.spacings.md};
  `,
);

const BenefitList = styled.ul(
  ({ theme }) => css`
    margin: ${theme.spacings.xxs} 0 0;
    padding-left: ${theme.spacings.md};
    list-style: disc;

    /* Same size as the rest of the card text. The docs styles make list items larger, so this rule needs the
       doubled class to win. */
    && li {
      margin-bottom: ${theme.spacings.xxs};
      font-size: ${theme.fonts.size.small};
    }
  `,
);

const OBJECTIVES = [
  {
    title: 'Consistency',
    objective:
      "Establish a unified set of principles, resources, and components to enhance consistency and improve user experience across Graylog's app.",
    benefits: [
      'Provides a single source of truth for product and engineering teams.',
      'Enhances quality through documented and applied standards.',
      'Improves user experience via consistent components, design interactions, and patterns.',
    ],
  },
  {
    title: 'Collaboration',
    objective:
      'Create an open, extensive, and evolving platform that is accessible to all stakeholders to facilitate collaboration among disciplines and teams.',
    benefits: [
      'Enhances collaboration between disciplines through shared tools and a common language.',
      'Lays the foundation for scalability.',
      'Improves the onboarding experience for new product and engineering team members.',
    ],
  },
  {
    title: 'Efficiency',
    objective:
      'Develop a unified system with appropriate governance to increase the speed at which product teams create new or improved components while reducing duplication.',
    benefits: [
      'Increases the productivity of designers and developers.',
      'Leverages the collective capabilities of multiple product teams for more effective delivery.',
      'Minimizes duplication of work across teams.',
      'Frees up time to focus on innovation through new technologies and frameworks.',
    ],
  },
];

export const Objectives = () => (
  <SpecGrid minColumnWidth={240}>
    {OBJECTIVES.map(({ title, objective, benefits }) => (
      <SpecCard key={title} title={<strong>{title}</strong>}>
        {objective}
        <BenefitsLabel>Benefits:</BenefitsLabel>
        <BenefitList>
          {benefits.map((benefit) => (
            <li key={benefit}>{benefit}</li>
          ))}
        </BenefitList>
      </SpecCard>
    ))}
  </SpecGrid>
);

// The illustrations have fixed colors, so their background is fixed too: Blue/9 in light and dark mode.
const Illustration = styled.div`
  display: flex;
  flex: 1;
  align-items: center;
  justify-content: center;
  aspect-ratio: 4 / 3;

  img {
    width: 55%;
    max-height: 75%;
  }
`;

const PRINCIPLES = [
  {
    title: 'Clarity',
    illustration: rocketSvg,
    description: 'Clear visuals and experiences enable users to feel confident using the platform.',
  },
  {
    title: 'Speed and Reliability',
    illustration: stopwatchSvg,
    description: 'Fast and steady behavior gives the user a sense of control and independence.',
  },
  {
    title: 'Intuitive Path',
    illustration: sproutSvg,
    description: 'Keeping a natural flow in mind when using the product helps users achieve their goals.',
  },
  {
    title: 'Delightful Experience',
    illustration: brainSvg,
    description: 'Users will continue using the platform if it makes them feel empowered.',
  },
];

export const Principles = () => (
  <SpecGrid>
    {PRINCIPLES.map(({ title, illustration, description }) => (
      <SpecCard
        key={title}
        preview={
          <SpecPreview>
            <Illustration>
              <img src={svgDataUri(illustration)} alt="" />
            </Illustration>
          </SpecPreview>
        }
        title={<strong>{title}</strong>}>
        {description}
      </SpecCard>
    ))}
  </SpecGrid>
);
