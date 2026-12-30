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

import { Modal } from 'components/bootstrap';
import { ElementDimensions, ModalSubmit } from 'components/common';
import MediaPreviewContext from 'components/common/media-preview/MediaPreviewContext';

import MDBaseEditor from './BaseEditor';
import Preview from './Preview';

// The editor needs a height in pixels, so the panes get a fixed height to measure.
const Panes = styled(ElementDimensions)(
  ({ theme }) => css`
    display: flex;
    gap: ${theme.spacings.md};
    height: 60vh;
  `,
);

const Pane = styled.div`
  width: 50%;
`;

type Props = {
  value: string;
  readOnly?: boolean;
  show: boolean;
  onChange: (newValue: string) => void;
  onClose: () => void;
  onDone?: (newValue?: string) => void;
  helpBlock?: React.ReactNode;
};

function EditorModal({
  value,
  readOnly = false,
  onChange,
  show,
  onClose,
  onDone = () => {},
  helpBlock = undefined,
}: Props) {
  const handleOnDone = () => {
    onDone(value);
    onClose();
  };

  return (
    <Modal isForm={!readOnly} show={show} onHide={onClose} bsSize="xlarge">
      <Modal.Header>
        <Modal.Title>Markdown Editor</Modal.Title>
      </Modal.Header>
      <Modal.Body>
        {helpBlock}
        <Panes>
          {({ height }) =>
            height > 0 && (
              <>
                <Pane>
                  <MDBaseEditor
                    onChange={onChange}
                    value={value}
                    readOnly={readOnly}
                    height={height}
                    onBlur={onChange}
                  />
                </Pane>
                <Pane>
                  {/* The overlay of enlarged images and diagrams would open behind this modal. */}
                  <MediaPreviewContext.Provider value={false}>
                    <Preview show value={value} height={height} />
                  </MediaPreviewContext.Provider>
                </Pane>
              </>
            )
          }
        </Panes>
      </Modal.Body>
      <Modal.Footer>
        <ModalSubmit submitButtonText="Done" submitButtonType="button" onSubmit={handleOnDone} onCancel={onClose} />
      </Modal.Footer>
    </Modal>
  );
}

export default EditorModal;
