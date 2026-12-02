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
import { createPortal } from 'react-dom';
import styled, { css } from 'styled-components';

import InteractableModal from 'components/common/InteractableModal';
import ModalSubmit from 'components/common/ModalSubmit';
import { MarkdownEditor } from 'components/common/MarkdownEditor';
import EmptyStatePreviewContext from 'views/components/contexts/EmptyStatePreviewContext';
import { EMPTY_STATE_MAX_LENGTH } from 'views/logic/widgets/emptyState';

const MODAL_WIDTH = 900;
const MODAL_HEIGHT = 400;
const MODAL_MIN_WIDTH = 450;

const Content = styled.div`
  padding-top: 10px;
`;

const Footer = styled.div`
  display: flex;
  justify-content: flex-end;
  padding: 10px 0;
`;

const Help = styled.p(
  ({ theme }) => css`
    color: ${theme.colors.text.secondary};
  `,
);

const Counter = styled.div<{ $exceedsLimit: boolean }>(
  ({ theme, $exceedsLimit }) => css`
    margin-top: 5px;
    text-align: right;
    color: ${$exceedsLimit ? theme.colors.text.severity.danger : theme.colors.text.secondary};
    font-size: ${theme.fonts.size.small};
  `,
);

type Props = {
  initialText: string | undefined;
  onSave: (text: string | undefined) => Promise<unknown>;
  onClose: () => void;
};

/**
 * Edits the markdown which is shown when a widget has no results. While it is open, the draft is previewed on top of
 * the widget, as long as an `EmptyStatePreviewProvider` wraps both the widget and the modal.
 */
const EmptyStateModal = ({ initialText, onSave, onClose }: Props) => {
  const { setText: setPreviewText } = useContext(EmptyStatePreviewContext);
  const [text, setText] = useState(initialText ?? '');
  const [isSubmitting, setIsSubmitting] = useState(false);
  const [error, setError] = useState<string | undefined>(undefined);
  const exceedsLimit = text.length > EMPTY_STATE_MAX_LENGTH;

  useEffect(() => {
    setPreviewText(text);
  }, [text, setPreviewText]);

  useEffect(() => () => setPreviewText(undefined), [setPreviewText]);

  const submit = async () => {
    setIsSubmitting(true);
    setError(undefined);

    try {
      await onSave(text.trim() ? text : undefined);
      onClose();
    } catch (e) {
      setError(e?.message ?? 'The empty state could not be saved.');
      setIsSubmitting(false);
    }
  };

  // Rendered in the body: a widget has transforms, `overflow: hidden` and a hidden action menu, which would clip or hide a modal rendered in place.
  // The modal never exceeds the window width.
  const modalWidth = Math.min(MODAL_WIDTH, window.innerWidth);

  return createPortal(
    <InteractableModal
      title="Edit Empty State"
      onClose={onClose}
      minHeight={380}
      minWidth={Math.min(MODAL_MIN_WIDTH, modalWidth)}
      size={{ width: `${modalWidth}`, height: `${MODAL_HEIGHT}` }}
      position={{
        x: Math.max(0, Math.round(window.innerWidth / 2 - modalWidth / 2)),
        y: Math.max(55, Math.round(window.innerHeight / 2 - MODAL_HEIGHT / 2)),
      }}>
      <Content>
        <Help>
          Markdown shown on top of the widget when it has no results. Leave it empty to show the default message.
        </Help>
        <MarkdownEditor id="widget-empty-state" value={text} height={150} onChange={setText} />
        <Counter $exceedsLimit={exceedsLimit}>{`${text.length} / ${EMPTY_STATE_MAX_LENGTH}`}</Counter>
        {exceedsLimit && (
          <div role="alert">The empty state text must not be longer than {EMPTY_STATE_MAX_LENGTH} characters.</div>
        )}
        {error && <div role="alert">{error}</div>}
      </Content>
      <Footer>
        <ModalSubmit
          submitButtonText="Save"
          submitLoadingText="Saving..."
          submitButtonType="button"
          isAsyncSubmit
          isSubmitting={isSubmitting}
          disabledSubmit={exceedsLimit}
          onSubmit={submit}
          onCancel={onClose}
        />
      </Footer>
    </InteractableModal>,
    document.body,
  );
};

export default EmptyStateModal;
