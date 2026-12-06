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
import { useCallback, useEffect, useMemo, useState } from 'react';
import ReactDom from 'react-dom';
import styled from 'styled-components';

import { Button } from 'components/bootstrap';
import { Icon } from 'components/common';
import zIndices from 'theme/z-indices';
import MediaPreviewContext from 'components/common/media-preview/MediaPreviewContext';

import MDBaseEditor from './BaseEditor';
import Preview from './Preview';

const Backdrop = styled.div`
  position: fixed;
  display: flex;
  flex-direction: column;
  align-items: center;
  inset: 0;
  z-index: ${zIndices.confirmModalOverlay};

  background-color: rgb(0 0 0 / 50%);
`;

const Content = styled.div`
  position: relative;
  display: flex;
  flex-direction: column;
  width: 75vw;
  max-width: 1000px;
  height: 65vh;
  top: 10vh;
  padding: 16px;

  background-color: ${({ theme }) => theme.colors.global.contentBackground};
  border: 1px solid ${({ theme }) => theme.colors.input.border};
  border-radius: 8px;
`;

const CloseIcon = styled(Icon)`
  margin-left: auto;
  cursor: pointer;
  color: ${({ theme }) => theme.colors.input.placeholder};

  &:hover {
    color: ${({ theme }) => theme.colors.text.primary};
  }
`;

const Row = styled.div`
  display: flex;
  flex-direction: row;
  align-items: stretch;
  justify-content: stretch;
  gap: 1rem;

  &#editor-body {
    flex-grow: 1;
  }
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
  const [height, setHeight] = useState<number>(0);
  const [localValue, setLocalValue] = useState<string>(value);

  useEffect(() => {
    const contentHeight = document.getElementById('editor-body')?.scrollHeight;
    setHeight(contentHeight);
  }, []);

  useEffect(() => setLocalValue(value), [value]);

  const handleOnChange = useCallback(
    (newValue: string) => {
      setLocalValue(newValue);
      onChange(newValue);
    },
    [onChange],
  );

  const handleOnDone = useCallback(() => {
    if (onDone) onDone(localValue);
    onClose();
  }, [localValue, onClose, onDone]);

  const Component = useMemo(
    () =>
      show ? (
        <Backdrop onClick={() => onClose()}>
          <Content onClick={(e: React.BaseSyntheticEvent) => e.stopPropagation()}>
            <Row>
              <h2 style={{ marginBottom: '1rem' }}>Markdown Editor</h2>
              <CloseIcon name="close" onClick={() => onClose()} />
            </Row>
            {helpBlock && <Row>{helpBlock}</Row>}
            <Row id="editor-body">
              {height > 0 && (
                <>
                  <div style={{ width: '50%' }}>
                    <MDBaseEditor
                      onChange={handleOnChange}
                      value={localValue}
                      readOnly={readOnly}
                      height={height}
                      onBlur={handleOnChange}
                    />
                  </div>
                  <div style={{ width: '50%' }}>
                    {/* The overlay of enlarged images and diagrams would open behind this modal. */}
                    <MediaPreviewContext.Provider value={false}>
                      <Preview show value={localValue} height={height} />
                    </MediaPreviewContext.Provider>
                  </div>
                </>
              )}
            </Row>
            <Row style={{ justifyContent: 'flex-end', marginTop: '1rem' }}>
              <Button onClick={() => onClose()}>Cancel</Button>
              <Button bsStyle="primary" onClick={handleOnDone}>
                Done
              </Button>
            </Row>
          </Content>
        </Backdrop>
      ) : null,
    [show, height, localValue, readOnly, onClose, handleOnDone, handleOnChange, helpBlock],
  );

  return <>{ReactDom.createPortal(Component, document.body)}</>;
}

export default EditorModal;
