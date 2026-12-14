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
import styled from 'styled-components';

// Source Sans Pro reserves much more space above the letters than below them, so text centered by its line box
// looks too low. Trimming the box to the cap height and the baseline centers the letters themselves.
// Browsers without support for text-box keep the regular line box.
export const TEXT_BOX_TRIM = 'trim-both cap alphabetic';

const Text = styled.span`
  display: block;
  text-box: ${TEXT_BOX_TRIM};
`;

type Child = ReturnType<typeof React.Children.toArray>[number];

const isText = (child: Child): child is string | number => typeof child === 'string' || typeof child === 'number';

// Splits the children into runs of text and other elements, e.g. ['Create', <Icon />] or [<Icon />, 'Create'].
const groupTextRuns = (children: React.ReactNode) =>
  React.Children.toArray(children).reduce<Array<Array<string | number> | Child>>((groups, child) => {
    const last = groups.at(-1);

    if (isText(child) && Array.isArray(last)) {
      last.push(child);
    } else {
      groups.push(isText(child) ? [child] : child);
    }

    return groups;
  }, []);

type Props = React.PropsWithChildren<{
  className?: string;
}>;

/**
 * Centers the letters of a label vertically, e.g. in buttons and badges.
 * text-box only applies to block containers, while these labels are flex containers,
 * so each run of text gets its own block. Other content, e.g. an icon next to the text, renders as is.
 */
const TrimmedText = ({ children = undefined, className = undefined }: Props) =>
  groupTextRuns(children).map((group, index) => {
    if (!Array.isArray(group)) {
      return group;
    }

    const text = group.join('');

    // Whitespace between elements has no width in a flex container either.
    if (text.trim() === '') {
      return null;
    }

    return (
      // eslint-disable-next-line react/no-array-index-key
      <Text key={`text-${index}`} className={className}>
        {text}
      </Text>
    );
  });

export default TrimmedText;
