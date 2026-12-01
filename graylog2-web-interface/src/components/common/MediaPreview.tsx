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

import Modal from 'components/bootstrap/Modal';
import Icon from 'components/common/Icon';
import IconButton from 'components/common/IconButton';
import Portal from 'components/common/Portal';
import useDisclosure from 'util/hooks/useDisclosure';

const EnlargeIcon = styled(Icon)(
  ({ theme }) => css`
    position: absolute;
    top: ${theme.spacings.xxs};
    right: ${theme.spacings.xxs};
    padding: ${theme.spacings.xxs};
    border-radius: 4px;
    background-color: ${theme.colors.global.contentBackground};
    color: ${theme.colors.text.secondary};
    opacity: 0;
    transition: opacity 0.15s ease-in-out;
  `,
);

const Trigger = styled.button`
  position: relative;
  display: inline-block;
  max-width: 100%;
  padding: 0;
  border: 0;
  background: none;
  color: inherit;
  font: inherit;
  text-align: inherit;
  cursor: zoom-in;

  &:hover ${EnlargeIcon}, &:focus-visible ${EnlargeIcon} {
    opacity: 1;
  }
`;

const CloseButton = styled(IconButton)(
  ({ theme }) => css`
    position: absolute;
    top: ${theme.spacings.xs};
    right: ${theme.spacings.xs};
  `,
);

const PreviewContent = styled.div(
  ({ theme }) => css`
    padding: ${theme.spacings.xl};
    text-align: center;
  `,
);

type Props = React.PropsWithChildren<{
  title: string;
  preview?: React.ReactNode;
  className?: string;
}>;

// Shows its content enlarged in an overlay when clicked. `preview` replaces the content in the overlay, e.g. to size it.
const MediaPreview = ({ children = undefined, title, preview = undefined, className = undefined }: Props) => {
  const [opened, { open, close }] = useDisclosure(false);

  return (
    <>
      <Trigger type="button" onClick={open} aria-label={`Enlarge ${title}`} title="Enlarge" className={className}>
        {children}
        <EnlargeIcon name="open_in_full" size="sm" />
      </Trigger>
      {/* Mantine skips its own portal in tests, which would put the overlay into e.g. a Markdown paragraph. */}
      <Portal>
        <Modal show={opened} onHide={close} rootProps={{ size: 'auto', centered: true }}>
          <CloseButton name="close" title="Close preview" onClick={close} />
          <PreviewContent>{preview ?? children}</PreviewContent>
        </Modal>
      </Portal>
    </>
  );
};

export default MediaPreview;
