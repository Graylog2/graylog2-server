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
import { useMemo, useState } from 'react';
import styled, { css } from 'styled-components';

import { BootstrapModalWrapper, Modal } from 'components/bootstrap';
import ModalSubmit from 'components/common/ModalSubmit';
import MDBaseEditor from 'components/common/MarkdownEditor/BaseEditor';
import AggregationWidgetConfig from 'views/logic/aggregationbuilder/AggregationWidgetConfig';
import type Widget from 'views/logic/widgets/Widget';
import { EmptyWidgetStateContent } from 'views/components/widgets/EmptyWidgetState';
import { EMPTY_STATE_MAX_LENGTH } from 'views/logic/widgets/emptyState';

const Help = styled.p(
  ({ theme }) => css`
    color: ${theme.colors.text.secondary};
  `,
);

const Preview = styled.div(
  ({ theme }) => css`
    height: 250px;
    margin-bottom: ${theme.spacings.md};
    padding: ${theme.spacings.sm};
    display: flex;
    border: 1px solid ${theme.colors.variant.lighter.default};
    border-radius: 4px;
    background-color: ${theme.colors.global.contentBackground};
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
  widget: Widget;
  onSave: (text: string | undefined) => Promise<unknown>;
  onClose: () => void;
};

/**
 * Edits the markdown which is shown when a widget has no results. The preview is a copy of the widget without data,
 * so it shows the skeleton of its visualization with the text which is currently being edited on top.
 */
const EmptyStateModal = ({ widget, onSave, onClose }: Props) => {
  const [text, setText] = useState(widget.emptyState ?? '');
  const [isSubmitting, setIsSubmitting] = useState(false);
  const [error, setError] = useState<string | undefined>(undefined);
  const exceedsLimit = text.length > EMPTY_STATE_MAX_LENGTH;

  const previewWidget = useMemo(() => widget.withEmptyState(text.trim() ? text : undefined), [widget, text]);
  const visualization = widget.config instanceof AggregationWidgetConfig ? widget.config.visualization : undefined;

  const submit = async () => {
    setIsSubmitting(true);
    setError(undefined);

    try {
      await onSave(text.trim() ? text : undefined);
      onClose();
    } catch (e) {
      setError(e instanceof Error ? e.message : 'The empty state could not be saved.');
      setIsSubmitting(false);
    }
  };

  return (
    <BootstrapModalWrapper showModal onHide={onClose} bsSize="large">
      <Modal.Header>
        <Modal.Title>Edit Empty State</Modal.Title>
      </Modal.Header>
      <Modal.Body>
        <Help>
          Markdown shown on top of the widget when it has no results. Leave it empty to show the default message.
        </Help>
        <Preview data-testid="empty-state-preview">
          <EmptyWidgetStateContent widget={previewWidget} visualization={visualization} />
        </Preview>
        <MDBaseEditor id="widget-empty-state" autoFocus value={text} height={180} onChange={setText} />
        <Counter $exceedsLimit={exceedsLimit}>{`${text.length} / ${EMPTY_STATE_MAX_LENGTH}`}</Counter>
        {exceedsLimit && (
          <div role="alert">The empty state text must not be longer than {EMPTY_STATE_MAX_LENGTH} characters.</div>
        )}
        {error && <div role="alert">{error}</div>}
      </Modal.Body>
      <Modal.Footer>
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
      </Modal.Footer>
    </BootstrapModalWrapper>
  );
};

export default EmptyStateModal;
