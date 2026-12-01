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

import { IconButton } from 'components/common';
import type Widget from 'views/logic/widgets/Widget';

import EmptyStateModal from './EmptyStateModal';
import useCanEditEmptyState from './useCanEditEmptyState';

type Props = {
  widget: Widget;
  onSave: (text: string | undefined) => Promise<unknown>;
};

/**
 * Opens a modal to edit the text shown when the widget has no results.
 * Only available for administrators, when the empty state editor feature is enabled.
 */
const EditEmptyStateButton = ({ widget, onSave }: Props) => {
  const [showModal, setShowModal] = useState(false);
  const canEdit = useCanEditEmptyState(widget);

  if (!canEdit) {
    return null;
  }

  return (
    <>
      <IconButton name="edit_note" title="Edit empty state" onClick={() => setShowModal(true)} />
      {showModal && (
        <EmptyStateModal initialText={widget.emptyState} onSave={onSave} onClose={() => setShowModal(false)} />
      )}
    </>
  );
};

export default EditEmptyStateButton;
