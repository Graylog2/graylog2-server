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
import { useContext } from 'react';
import styled, { css } from 'styled-components';

import Modal from 'components/bootstrap/Modal';
import Icon from 'components/common/Icon';
import Portal from 'components/common/Portal';
import ZoomableContent from 'components/common/media-preview/ZoomableContent';
import MediaPreviewContext from 'components/common/media-preview/MediaPreviewContext';
import InteractiveContext from 'views/components/contexts/InteractiveContext';
import useDisclosure from 'util/hooks/useDisclosure';

// Above the trigger, but clicks outside of the actions still reach it.
const Corner = styled.span(
  ({ theme }) => css`
    position: absolute;
    top: ${theme.spacings.xxs};
    right: ${theme.spacings.xxs};
    display: flex;
    align-items: center;
    gap: ${theme.spacings.xxs};
    padding: ${theme.spacings.xxs};
    border-radius: 4px;
    background-color: ${theme.colors.global.contentBackground};
    color: ${theme.colors.text.secondary};
    opacity: 0;
    transition: opacity 0.15s ease-in-out;
    pointer-events: none;

    > * {
      pointer-events: auto;
    }

    > :last-child {
      pointer-events: none;
    }
  `,
);

const Container = styled.span`
  position: relative;
  display: inline-block;
  max-width: 100%;

  &:hover ${Corner}, &:has(:focus-visible) ${Corner} {
    opacity: 1;
  }
`;

const Trigger = styled.button`
  display: block;
  width: 100%;
  padding: 0;
  border: 0;
  background: none;
  color: inherit;
  font: inherit;
  text-align: inherit;
  cursor: zoom-in;
`;

// The largest size previews take before zooming, leaving room for the overlay's toolbar and padding.
export const PREVIEW_MAX_WIDTH = '80vw';
export const PREVIEW_MAX_HEIGHT = '70vh';

type Props = React.PropsWithChildren<{
  title: string;
  preview?: React.ReactNode;
  actions?: React.ReactNode;
  className?: string;
}>;

// Shows its content enlarged in an overlay when clicked. `preview` replaces the content in the overlay, e.g. to size it.
// `actions` show on hover and in the overlay's toolbar.
const MediaPreview = ({
  children = undefined,
  title,
  preview = undefined,
  actions = undefined,
  className = undefined,
}: Props) => {
  const [opened, { open, close }] = useDisclosure(false);
  const turnedOn = useContext(MediaPreviewContext);
  // E.g. on dashboards in full screen mode.
  const interactive = useContext(InteractiveContext) !== 'disabled';
  const enabled = turnedOn && interactive;

  if (!enabled) {
    return children;
  }

  return (
    <>
      <Container className={className}>
        <Trigger type="button" onClick={open} aria-label={`Enlarge ${title}`} title="Enlarge">
          {children}
        </Trigger>
        <Corner>
          {actions}
          <Icon name="open_in_full" size="sm" />
        </Corner>
      </Container>
      {/* Mantine skips its own portal in tests, which would put the overlay into e.g. a Markdown paragraph. */}
      <Portal>
        <Modal show={opened} onHide={close} rootProps={{ size: 'auto', centered: true }}>
          <ZoomableContent onClose={close} actions={actions}>
            {preview ?? children}
          </ZoomableContent>
        </Modal>
      </Portal>
    </>
  );
};

export default MediaPreview;
