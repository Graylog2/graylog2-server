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
import { useCallback, useContext, useState } from 'react';
import styled, { css } from 'styled-components';

import { Button } from 'components/bootstrap';
import { Icon } from 'components/common';
import { MarkdownEditor, MarkdownPreview } from 'components/common/MarkdownEditor';
import WidgetContext from 'views/components/contexts/WidgetContext';
import useViewsDispatch from 'views/stores/useViewsDispatch';
import { updateEmptyState } from 'views/logic/slices/widgetActions';
import { DEFAULT_EMPTY_STATE_MARKDOWN } from 'views/logic/widgets/emptyState';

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

const EmptyStateConfiguration = () => {
  const widget = useContext(WidgetContext);
  const dispatch = useViewsDispatch();
  const [expanded, setExpanded] = useState(false);
  const onChange = useCallback((newText: string) => dispatch(updateEmptyState(widget, newText)), [dispatch, widget]);

  if (!widget) {
    return null;
  }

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
          <MarkdownEditor id="widget-empty-state" value={widget.emptyState ?? ''} height={120} onChange={onChange} />
        </>
      )}
    </Container>
  );
};

export default EmptyStateConfiguration;
