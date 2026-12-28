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
import { createContext, useContext } from 'react';
import { render, screen } from 'wrappedTestingLibrary';

import usePluginEntities from 'hooks/usePluginEntities';
import { asMock } from 'helpers/mocking';
import AggregationWidget from 'views/logic/aggregationbuilder/AggregationWidget';
import type Widget from 'views/logic/widgets/Widget';
import type { WidgetMenuActionType } from 'views/components/widgets/Types';

import useWidgetExportActionComponent from './useWidgetExportActionComponent';

jest.mock('hooks/usePluginEntities');

const LicenseContext = createContext(false);
const useLicenseCondition = () => useContext(LicenseContext);

const actionTitles = new Map<WidgetMenuActionType['component'], string>();

const exportAction = (title: string, isHidden?: (widget: Widget) => boolean): WidgetMenuActionType => {
  const component = () => <span>{title}</span>;
  actionTitles.set(component, title);

  return { type: title, position: 'menu', isHidden, component };
};

const ExportAction = ({ widget }: { widget: Widget }) => {
  const exportActionComponent = useWidgetExportActionComponent(widget);

  return <span>{actionTitles.get(exportActionComponent) ?? 'No export action'}</span>;
};

const SUT = ({ licensed, widget = AggregationWidget.empty() }: { licensed: boolean; widget?: Widget }) => (
  <LicenseContext.Provider value={licensed}>
    <ExportAction widget={widget} />
  </LicenseContext.Provider>
);

describe('useWidgetExportActionComponent', () => {
  it('returns the first action whose condition is met and which is not hidden', async () => {
    asMock(usePluginEntities).mockReturnValue([
      { useCondition: () => false, action: exportAction('Unavailable export') },
      { useCondition: useLicenseCondition, action: exportAction('Hidden export', () => true) },
      { useCondition: useLicenseCondition, action: exportAction('Licensed export') },
    ]);

    render(<SUT licensed />);

    await screen.findByText('Licensed export');
  });

  it('supports conditions which are hooks when rerendering and when the condition changes', async () => {
    const widget = AggregationWidget.empty();
    asMock(usePluginEntities).mockReturnValue([
      { useCondition: useLicenseCondition, action: exportAction('Licensed export') },
    ]);

    const { rerender } = render(<SUT licensed={false} widget={widget} />);

    await screen.findByText('No export action');

    rerender(<SUT licensed={false} widget={widget} />);
    rerender(<SUT licensed widget={widget} />);

    await screen.findByText('Licensed export');

    rerender(<SUT licensed widget={widget} />);

    await screen.findByText('Licensed export');
  });
});
