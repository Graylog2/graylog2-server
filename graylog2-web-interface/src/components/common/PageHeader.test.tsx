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
import { render, screen } from 'wrappedTestingLibrary';

import { AssistantPageContextProvider, useAssistantPageSelector } from 'components/assistant';

import PageHeader from './PageHeader';

const AssistantDescription = () => <pre>{useAssistantPageSelector(({ description }) => description ?? 'none')}</pre>;

describe('PageHeader', () => {
  it('tells the Assistant what the page is for', async () => {
    render(
      <AssistantPageContextProvider>
        <PageHeader title="Detection Chains">
          <span>
            Detection chains correlate several <b>detections</b> into one finding.
          </span>
        </PageHeader>
        <AssistantDescription />
      </AssistantPageContextProvider>,
    );

    await screen.findByText('Detection chains correlate several detections into one finding.', { selector: 'pre' });
  });

  it('leaves the description out for a header without one', async () => {
    render(
      <AssistantPageContextProvider>
        <PageHeader title="Detection Chains" />
        <AssistantDescription />
      </AssistantPageContextProvider>,
    );

    await screen.findByText('none');
  });
});
