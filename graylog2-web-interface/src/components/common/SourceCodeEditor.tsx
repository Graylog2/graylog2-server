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
import { useCallback, useEffect, useImperativeHandle, useRef, useState } from 'react';
import isFinite from 'lodash/isFinite';
import { Resizable } from 'react-resizable';
import type { ResizeCallbackData } from 'react-resizable';
import AceEditor from 'react-ace';
import styled, { css } from 'styled-components';
import type { IAnnotation } from 'react-ace';
import type { Ace } from 'ace-builds';

import OverlayTrigger from 'components/common/OverlayTrigger';
import { Button, ButtonGroup, ButtonToolbar } from 'components/bootstrap';
import PipelineRulesMode from 'components/rules/mode-pipeline';
import { useRuleFunctionDescriptors } from 'components/rules/hooks/useRules';
import zIndices from 'theme/z-indices';

import ClipboardButton from './ClipboardButton';
import Icon from './Icon';
import { removeUnbundledCommands } from './webpack-resolver';

import 'ace-builds/src-min-noconflict/mode-markdown';
import './ace/theme-graylog';

type ContainerProps = {
  $resizable: boolean;
};
const SourceCodeContainer = styled.div<ContainerProps>(
  ({ $resizable, theme }) => css`
    .react-resizable-handle {
      z-index: ${zIndices.resizeHandle}; /* Ensure resize handle is over text editor */
      display: ${$resizable ? 'block' : 'none'};
    }

    ${theme.components.aceEditor}
  `,
);

const Toolbar = styled.div(
  ({ theme }) => css`
    background: ${theme.colors.global.contentBackground};
    border: 1px solid ${theme.colors.input.border};
    border-bottom: 0;
    border-radius: 0;

    .btn-link {
      color: ${theme.colors.variant.dark.info};

      &:hover {
        color: ${theme.colors.variant.darkest.info};
        background-color: ${theme.colors.variant.lightest.info};
      }

      &.disabled,
      &[disabled] {
        color: ${theme.colors.text.disabled};

        &:hover {
          color: ${theme.colors.text.disabled};
        }
      }
    }
  `,
);

type AvailableModes = 'markdown' | 'text' | 'pipeline';

/**
 * Component that renders a source code editor input. This is what powers the pipeline rules and collector
 * editors.
 *
 * **Note:** The component needs to be used in a [controlled way](https://reactjs.org/docs/forms.html#controlled-components).
 * Letting the component handle its own internal state may lead to weird errors while typing.
 */
type Props = {
  annotations?: Array<IAnnotation>;
  focus?: boolean;
  fontSize?: number;
  height?: number;
  width?: number;
  id: string;
  innerRef?: React.MutableRefObject<AceEditor>;
  mode?: AvailableModes;
  onLoad?: () => void;
  onChange?: (value: string) => void;
  onBlur?: () => void;
  transformPastedText?: (text: string) => string;
  readOnly?: boolean;
  resizable?: boolean;
  toolbar?: boolean;
  value?: string;
  wrapEnabled?: boolean;
};

const overlay = (
  <>Press Ctrl+V (&#8984;V in macOS) or select Edit&thinsp;&rarr;&thinsp;Paste to paste from clipboard.</>
);

const SourceCodeEditor = ({
  annotations = [],
  focus = false,
  fontSize = 13,
  height: initialHeight = 200,
  width: initialWidth = Infinity,
  id,
  innerRef = undefined,
  mode = 'text',
  onLoad = () => {},
  onChange = () => {},
  onBlur = () => {},
  transformPastedText = undefined,
  readOnly = false,
  resizable = true,
  toolbar = true,
  value = undefined,
  wrapEnabled = false,
}: Props) => {
  const reactAce = useRef<AceEditor>(undefined);
  const [size, setSize] = useState({ height: initialHeight, width: initialWidth });
  const [selectedText, setSelectedText] = useState('');
  const [undoState, setUndoState] = useState({ hasUndo: false, hasRedo: false });

  useImperativeHandle(innerRef, () => reactAce.current, []);

  const updateUndoState = useCallback(() => {
    const undoManager = reactAce.current.editor.getSession().getUndoManager();

    setUndoState({ hasUndo: undoManager.hasUndo(), hasRedo: undoManager.hasRedo() });
  }, []);

  useEffect(() => {
    const { editor } = reactAce.current;

    removeUnbundledCommands(editor);
    editor.on('change', updateUndoState);
    // Keyboard undo and redo update the history only after their changes.
    editor.commands.on('afterExec', updateUndoState);

    return () => {
      editor.off('change', updateUndoState);
      editor.commands.off('afterExec', updateUndoState);
    };
  }, [updateUndoState]);

  useEffect(() => {
    if (!transformPastedText) {
      return undefined;
    }

    const { editor } = reactAce.current;
    // Ace inserts the text of the event object, after its listeners ran.
    const handlePaste = (event: { text: string }) => {
      // eslint-disable-next-line no-param-reassign
      event.text = transformPastedText(event.text);
    };

    editor.on('paste', handlePaste);

    return () => editor.off('paste', handlePaste);
  }, [transformPastedText]);

  const { data: ruleFunctions } = useRuleFunctionDescriptors({ enabled: mode === 'pipeline' });

  useEffect(() => {
    if (mode !== 'pipeline' || !ruleFunctions) {
      return;
    }

    const functionNames = ruleFunctions.map(({ name }) => name).join('|');

    reactAce.current.editor.getSession().setMode(new PipelineRulesMode(functionNames));
  }, [mode, ruleFunctions]);

  useEffect(() => {
    if (resizable) {
      reactAce.current.editor.resize();
    }
  }, [resizable, initialHeight, initialWidth, size.height, size.width]);

  const handleResize = (_event: React.SyntheticEvent, { size: { height, width } }: ResizeCallbackData) =>
    setSize({ height, width });

  const focusEditor = () => reactAce.current.editor.focus();

  const handleUndo = () => {
    reactAce.current.editor.undo();
    updateUndoState();
    focusEditor();
  };

  const handleRedo = () => {
    reactAce.current.editor.redo();
    updateUndoState();
    focusEditor();
  };

  const handleSelectionChange = (selection: Ace.Selection) => {
    if (!toolbar || readOnly) {
      return;
    }

    setSelectedText(reactAce.current.editor.getSession().getTextRange(selection.getRange()));
  };

  const validCssWidth = isFinite(size.width) ? size.width : '100%';

  return (
    <div className="source-code-editor">
      {toolbar && (
        <Toolbar style={{ width: validCssWidth }}>
          <ButtonToolbar>
            <ButtonGroup>
              <ClipboardButton
                title={<Icon size="sm" name="content_copy" />}
                bsStyle="link"
                bsSize="sm"
                onSuccess={focusEditor}
                text={selectedText}
                buttonTitle="Copy (Ctrl+C / &#8984;C)"
                disabled={readOnly || selectedText === ''}
              />
              <OverlayTrigger placement="top" trigger="click" overlay={overlay} rootClose width={250}>
                <Button bsStyle="link" bsSize="sm" title="Paste (Ctrl+V / &#8984;V)" disabled={readOnly}>
                  <Icon size="sm" name="content_paste" />
                </Button>
              </OverlayTrigger>
            </ButtonGroup>
            <ButtonGroup>
              <Button
                bsStyle="link"
                bsSize="sm"
                onClick={handleUndo}
                title="Undo (Ctrl+Z / &#8984;Z)"
                disabled={readOnly || !undoState.hasUndo}>
                <Icon size="sm" name="undo" />
              </Button>
              <Button
                bsStyle="link"
                bsSize="sm"
                onClick={handleRedo}
                title="Redo (Ctrl+Shift+Z / &#8984;&#8679;Z)"
                disabled={readOnly || !undoState.hasRedo}>
                <Icon size="sm" name="redo" />
              </Button>
            </ButtonGroup>
          </ButtonToolbar>
        </Toolbar>
      )}
      <Resizable height={size.height} width={size.width} minConstraints={[200, 200]} onResize={handleResize}>
        <SourceCodeContainer style={{ height: size.height, width: validCssWidth }} $resizable={resizable}>
          <AceEditor
            ref={reactAce}
            annotations={annotations}
            // Convert Windows line breaks to Unix. See issue #7889
            // With keyboard accessibility, Tab reaches the editor without typing in it: Enter starts editing,
            // and Escape stops it, so keyboard users can leave the editor with Tab.
            setOptions={{ newLineMode: 'unix', enableKeyboardAccessibility: true }}
            focus={focus}
            fontSize={fontSize}
            // The pipeline mode is set in an effect, once the rule functions are loaded.
            mode={mode === 'pipeline' ? 'text' : mode}
            theme="graylog"
            name={id}
            height="100%"
            onLoad={onLoad}
            onChange={onChange}
            onBlur={onBlur}
            onSelectionChange={handleSelectionChange}
            readOnly={readOnly}
            value={value}
            width="100%"
            wrapEnabled={wrapEnabled}
          />
        </SourceCodeContainer>
      </Resizable>
    </div>
  );
};

export default SourceCodeEditor;
