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
import { fireEvent, render as renderWithWrapper, screen, waitFor } from 'wrappedTestingLibrary';
import userEvent from '@testing-library/user-event';

import HotkeysProvider from 'contexts/HotkeysProvider';
import MediaPreviewContext from 'components/common/media-preview/MediaPreviewContext';
import InteractiveContext from 'views/components/contexts/InteractiveContext';

import MediaPreview from './MediaPreview';

const render = (ui: React.ReactElement) => renderWithWrapper(<HotkeysProvider>{ui}</HotkeysProvider>);

describe('MediaPreview', () => {
  beforeAll(() => {
    HTMLElement.prototype.setPointerCapture = jest.fn();
  });

  it('shows the preview in an overlay on click and closes it with Escape', async () => {
    render(
      <MediaPreview title="chart" preview={<span>Large chart</span>}>
        <span>Small chart</span>
      </MediaPreview>,
    );

    await userEvent.click(await screen.findByRole('button', { name: 'Enlarge chart' }));

    await screen.findByText('Large chart');

    await userEvent.keyboard('{Escape}');

    await waitFor(() => expect(screen.queryByText('Large chart')).not.toBeInTheDocument());
  });

  it('zooms with the toolbar, the keyboard and ctrl + wheel', async () => {
    render(
      <MediaPreview title="chart" preview={<span>Large chart</span>}>
        <span>Small chart</span>
      </MediaPreview>,
    );

    await userEvent.click(await screen.findByRole('button', { name: 'Enlarge chart' }));
    const zoomIn = await screen.findByRole('button', { name: 'Zoom in' });
    const reset = await screen.findByRole('button', { name: 'Reset zoom' });

    await userEvent.click(zoomIn);
    expect(reset).toHaveTextContent('150%');

    await userEvent.keyboard('+');
    expect(reset).toHaveTextContent('200%');

    await userEvent.keyboard('0');
    expect(reset).toHaveTextContent('100%');

    fireEvent.wheel(await screen.findByText('Large chart'), { deltaY: -50, ctrlKey: true });
    expect(reset).toHaveTextContent('165%');

    await userEvent.click(zoomIn);
    await userEvent.click(zoomIn);
    await userEvent.click(zoomIn);

    expect(reset).toHaveTextContent('400%');
    expect(zoomIn).toBeDisabled();
  });

  it('zooms in by click and out with Shift + click, but keeps clicks on text for selecting it', async () => {
    render(
      <MediaPreview
        title="chart"
        preview={
          <div>
            <span>Large chart</span>
            <svg>
              <text>Label</text>
            </svg>
          </div>
        }>
        <span>Small chart</span>
      </MediaPreview>,
    );

    await userEvent.click(await screen.findByRole('button', { name: 'Enlarge chart' }));
    const reset = await screen.findByRole('button', { name: 'Reset zoom' });

    const chart = await screen.findByText('Large chart');

    await userEvent.click(chart);
    await userEvent.click(chart);
    expect(reset).toHaveTextContent('200%');

    await userEvent.click(await screen.findByText('Label'));
    expect(reset).toHaveTextContent('200%');

    const user = userEvent.setup();
    await user.keyboard('{Shift>}');
    await user.click(chart);
    await user.keyboard('{/Shift}');
    expect(reset).toHaveTextContent('150%');
  });

  it.each([
    [
      'previews are turned off',
      ({ children }: React.PropsWithChildren) => (
        <MediaPreviewContext.Provider value={false}>{children}</MediaPreviewContext.Provider>
      ),
    ],
    [
      'interaction is disabled',
      ({ children }: React.PropsWithChildren) => (
        <InteractiveContext.Provider value="disabled">{children}</InteractiveContext.Provider>
      ),
    ],
  ])('shows only the content where %s', async (_case, Wrapper) => {
    render(
      <Wrapper>
        <MediaPreview title="chart">
          <span>Chart</span>
        </MediaPreview>
      </Wrapper>,
    );

    await screen.findByText('Chart');

    expect(screen.queryByRole('button', { name: 'Enlarge chart' })).not.toBeInTheDocument();
  });

  it('closes the overlay with its close button', async () => {
    render(
      <MediaPreview title="chart">
        <span>Chart</span>
      </MediaPreview>,
    );

    await userEvent.click(await screen.findByRole('button', { name: 'Enlarge chart' }));
    await userEvent.click(await screen.findByRole('button', { name: 'Close preview' }));

    await waitFor(() => expect(screen.getAllByText('Chart')).toHaveLength(1));
  });
});
