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
import { useContext, useEffect, useMemo, useRef, useState } from 'react';
import styled, { css } from 'styled-components';
import debounce from 'lodash/debounce';

import { Button } from 'components/bootstrap';
import { Icon } from 'components/common';
import { MarkdownEditor, MarkdownPreview } from 'components/common/MarkdownEditor';
import WidgetContext from 'views/components/contexts/WidgetContext';
import DisableSubmissionStateContext from 'views/components/contexts/DisableSubmissionStateContext';
import WidgetEditApplyAllChangesContext from 'views/components/contexts/WidgetEditApplyAllChangesContext';
import useViewsDispatch from 'views/stores/useViewsDispatch';
import { updateEmptyState } from 'views/logic/slices/widgetActions';
import type Widget from 'views/logic/widgets/Widget';
import { DEFAULT_EMPTY_STATE_MARKDOWN, EMPTY_STATE_MAX_LENGTH } from 'views/logic/widgets/emptyState';

const DISABLE_SUBMISSION_KEY = 'widget-empty-state-configuration';

const Container = styled.div`
  margin-bottom: 10px;
`;

const ToggleButton = styled(Button)`
  padding: 0;
  display: block;
`;

const Help = styled.div(
  ({ theme }) => css`
    margin: 5px 0;
    color: ${theme.colors.text.secondary};
    font-size: ${theme.fonts.size.small};
  `,
);

const DefaultMessage = styled.div`
  margin-bottom: 10px;
`;

const Counter = styled.div<{ $exceedsLimit: boolean }>(
  ({ theme, $exceedsLimit }) => css`
    margin-top: 5px;
    text-align: right;
    color: ${$exceedsLimit ? theme.colors.text.severity.danger : theme.colors.text.secondary};
    font-size: ${theme.fonts.size.small};
  `,
);

const LimitError = styled.div(
  ({ theme }) => css`
    margin-top: 5px;
    color: ${theme.colors.text.severity.danger};
    font-size: ${theme.fonts.size.small};
  `,
);

const normalizeEmptyState = (text: string) => (text.trim() ? text : undefined);

const useDisableSubmission = (disabled: boolean) => {
  const { setDisabled } = useContext(DisableSubmissionStateContext);
  const latestSetDisabled = useRef(setDisabled);

  useEffect(() => {
    latestSetDisabled.current = setDisabled;
  }, [setDisabled]);

  useEffect(() => setDisabled(DISABLE_SUBMISSION_KEY, disabled), [disabled, setDisabled]);

  // `setDisabled` changes with every update of the submission state, so only the latest one may re-enable on unmount.
  useEffect(() => () => latestSetDisabled.current(DISABLE_SUBMISSION_KEY, false), []);
};

const EmptyStateConfiguration = () => {
  const widget = useContext(WidgetContext);
  const dispatch = useViewsDispatch();
  const { bindApplyEmptyStateChanges } = useContext(WidgetEditApplyAllChangesContext);
  const [expanded, setExpanded] = useState(false);
  const [text, setText] = useState(widget?.emptyState ?? '');
  const [textWidgetId, setTextWidgetId] = useState(widget?.id);
  // The latest change which has not been dispatched yet.
  const [pendingChange, setPendingChange] = useState<{ text: string } | undefined>(undefined);
  const exceedsLimit = text.length > EMPTY_STATE_MAX_LENGTH;

  // Only take over the stored text when a different widget is edited. The store normalizes whitespace-only text to
  // `undefined`, syncing on every change would clear what the user is typing.
  if (widget?.id !== textWidgetId) {
    setTextWidgetId(widget?.id);
    setText(widget?.emptyState ?? '');
    setPendingChange(undefined);
  }

  const dispatchEmptyState = useMemo(
    () =>
      debounce((targetWidget: Widget, newText: string) => {
        setPendingChange(undefined);
        dispatch(updateEmptyState(targetWidget, newText));
      }, 200),
    [dispatch],
  );

  // Pending changes are dropped when the editor is closed (e.g. on cancel), they must not be applied afterwards.
  useEffect(() => () => dispatchEmptyState.cancel(), [dispatchEmptyState]);

  // Pending changes are applied when the widget is submitted before the debounced dispatch happened.
  useEffect(() => {
    bindApplyEmptyStateChanges((newWidget: Widget) => {
      if (!pendingChange) {
        return undefined;
      }

      dispatchEmptyState.cancel();
      setPendingChange(undefined);

      return newWidget.withEmptyState(normalizeEmptyState(pendingChange.text));
    });

    return () => bindApplyEmptyStateChanges(undefined);
  }, [bindApplyEmptyStateChanges, dispatchEmptyState, pendingChange]);

  useDisableSubmission(exceedsLimit);

  if (!widget) {
    return null;
  }

  const onChange = (newText: string) => {
    setText(newText);

    if (newText.length > EMPTY_STATE_MAX_LENGTH) {
      dispatchEmptyState.cancel();
      setPendingChange(undefined);

      return;
    }

    setPendingChange({ text: newText });
    dispatchEmptyState(widget, newText);
  };

  return (
    <Container>
      <ToggleButton bsStyle="link" bsSize="xs" aria-expanded={expanded} onClick={() => setExpanded((cur) => !cur)}>
        Empty State Configuration
        <Icon name={expanded ? 'keyboard_arrow_up' : 'keyboard_arrow_down'} />
      </ToggleButton>
      {expanded && (
        <>
          <Help>
            Markdown shown when this widget has no results. Leave it empty to show the default message:
          </Help>
          <DefaultMessage data-testid="default-empty-state">
            <MarkdownPreview value={DEFAULT_EMPTY_STATE_MARKDOWN} show />
          </DefaultMessage>
          <MarkdownEditor id="widget-empty-state" value={text} height={120} onChange={onChange} />
          <Counter $exceedsLimit={exceedsLimit}>{`${text.length} / ${EMPTY_STATE_MAX_LENGTH}`}</Counter>
        </>
      )}
      {exceedsLimit && (
        <LimitError role="alert">
          The empty state text must not be longer than {EMPTY_STATE_MAX_LENGTH} characters.
        </LimitError>
      )}
    </Container>
  );
};

export default EmptyStateConfiguration;
