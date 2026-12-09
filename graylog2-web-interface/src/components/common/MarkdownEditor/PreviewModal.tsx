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

import { Button, Modal } from 'components/bootstrap';
import { ModalButtonToolbar } from 'components/common';
import MediaPreviewContext from 'components/common/media-preview/MediaPreviewContext';

import Preview from './Preview';

type Props = {
  value: string;
  show: boolean;
  onClose: () => void;
};

function PreviewModal({ value, show, onClose }: Props) {
  return (
    <Modal show={show} onHide={onClose}>
      <Modal.Header>
        <Modal.Title>Markdown Preview</Modal.Title>
      </Modal.Header>
      <Modal.Body>
        {/* The overlay of enlarged images and diagrams would open behind this modal. */}
        <MediaPreviewContext.Provider value={false}>
          <Preview value={value} show />
        </MediaPreviewContext.Provider>
      </Modal.Body>
      <Modal.Footer>
        <ModalButtonToolbar>
          <Button onClick={onClose}>Close</Button>
        </ModalButtonToolbar>
      </Modal.Footer>
    </Modal>
  );
}

export default PreviewModal;
