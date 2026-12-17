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
import { act, render, screen } from 'wrappedTestingLibrary';
import userEvent from '@testing-library/user-event';
import { defaultUser as mockDefaultUser } from 'defaultMockValues';

import useLocation from 'routing/useLocation';
import useSendTelemetry from 'logic/telemetry/useSendTelemetry';
import { asMock } from 'helpers/mocking';
import { simpleEventDefinition as mockEventDefinition } from 'fixtures/eventDefinition';
import useScopePermissions from 'hooks/useScopePermissions';
import useCurrentUser from 'hooks/useCurrentUser';
import usePluginEntities from 'hooks/usePluginEntities';
import useEventDefinitionConfigFromLocalStorage from 'components/event-definitions/hooks/useEventDefinitionConfigFromLocalStorage';
import useEventDefinitionMutations from 'components/event-definitions/hooks/useEventDefinitionMutations';
import UserNotification from 'util/UserNotification';
import { SYSTEM_EVENT_DEFINITION_TYPE as mockSYSTEM_EVENT_DEFINITION_TYPE } from 'components/event-definitions/constants';
import type { PermissionsByScopeReturnType } from 'hooks/useScopePermissions';
import type { GenericEntityType } from 'logic/lookup-tables/types';
import fetch from 'logic/rest/FetchProvider';
import type {
  EventDefinition,
  EventDefinitionFormControlsProps,
} from 'components/event-definitions/event-definitions-types';

import EventDefinitionFormContainer from './EventDefinitionFormContainer';

const mockAggregationEventDefinition = {
  ...mockEventDefinition,
  config: {
    ...mockEventDefinition.config,
    query: 'http_response_code:400',
  },
};

const exampleEntityScopeMutable: PermissionsByScopeReturnType = {
  loadingScopePermissions: false,
  scopePermissions: { is_mutable: true },
  checkPermissions: (_inEntity: Partial<GenericEntityType>) => true,
};

const exampleEntityScopeImmutable: PermissionsByScopeReturnType = {
  loadingScopePermissions: false,
  scopePermissions: { is_mutable: false },
  checkPermissions: (_inEntity: Partial<GenericEntityType>) => false,
};

jest.mock('react-router-dom', () => {
  const original = jest.requireActual('react-router-dom');

  return {
    ...original,
    useNavigate: () => jest.fn(),
  };
});

jest.mock('stores/connect', () => ({
  __esModule: true,
  useStore: jest.fn((store) => store.getInitialState()),
  default: jest.fn(
    (
      Component: React.ComponentType<React.ComponentProps<any>>,
      stores: { [key: string]: any },
      _mapProps: (args: { [key: string]: any }) => any,
    ) => {
      const storeProps = Object.fromEntries(
        Object.entries(stores).map(([key, store]) => [key, store.getInitialState()]),
      );
      const componentProps = {
        ...storeProps,
        eventDefinition: {
          ...mockEventDefinition,
          config: {
            ...mockEventDefinition.config,
            query: 'http_response_code:400',
          },
        },
      };

      const ConnectStoreWrapper = () => <Component {...componentProps} />;

      return ConnectStoreWrapper;
    },
  ),
}));

jest.mock('logic/rest/FetchProvider', () => {
  const mockFetch = jest.fn(() => Promise.resolve({}));
  const MockBuilder = () => ({ json: () => ({ build: () => Promise.resolve({}) }) });

  return { __esModule: true, default: mockFetch, Builder: MockBuilder };
});

const mockEntityTypes = {
  aggregation_functions: [
    'avg',
    'card',
    'count',
    'max',
    'min',
    'sum',
    'stddev',
    'sumofsquares',
    'variance',
    'percentage',
    'percentile',
    'latest',
  ],
  field_provider_types: ['template-v1', 'lookup-v1'],
  processor_types: ['aggregation-v1', mockSYSTEM_EVENT_DEFINITION_TYPE, 'correlation-v1', 'anomaly-v1', 'sigma-v1'],
  storage_handler_types: ['persist-to-streams-v1'],
};

const mockEventNotifications = [
  {
    id: 'mock-notification-id',
    title: 'mock-notification-title',
    description: 'mock-notification-description',
    config: {
      body_template: '',
      email_recipients: ['test-user@graylog.com'],
      html_body_template: '',
      lookup_recipient_emails: false,
      lookup_reply_to_email: false,
      lookup_sender_email: false,
      recipients_lut_key: null,
      recipients_lut_name: null,
      reply_to: '',
      reply_to_lut_key: null,
      reply_to_lut_name: null,
      sender: 'info-test@graylog.com',
      sender_lut_key: null,
      sender_lut_name: null,
      subject: 'Mock test email notification subject',
      time_zone: 'UTC',
      type: 'email-notification-v1',
      user_recipients: [],
    },
  },
];

jest.mock('stores/event-notifications/EventNotificationsStore', () => ({
  EventNotificationsActions: { listAll: jest.fn() },
  EventNotificationsStore: {
    listen: () => jest.fn(),
    getInitialState: () => ({
      all: mockEventNotifications,
      allLegacyTypes: [],
      notifications: mockEventNotifications,
      query: '',
      pagination: {
        count: 1,
        page: 1,
        pageSize: 10,
        total: 1,
        grandTotal: 1,
      },
    }),
  },
}));

jest.mock('stores/configurations/ConfigurationsStore', () => ({
  ConfigurationsActions: {
    listEventsClusterConfig: jest.fn(() =>
      Promise.resolve({
        events_catchup_window: 3600000,
        events_notification_default_backlog: 50,
        events_notification_retry_period: 300000,
        events_notification_tcp_keepalive: false,
        events_search_timeout: 60000,
      }),
    ),
  },
}));

jest.mock('stores/users/CurrentUserStore', () => ({
  __esModule: true,
  CurrentUserStore: {
    listen: () => jest.fn(),
    getInitialState: () => ({ currentUser: mockDefaultUser.toJSON() }),
  },
}));

jest.mock('logic/telemetry/withTelemetry', () => ({
  __esModule: true,
  default: (Component: React.FC) => (props: any) => (
    <Component
      {...props}
      streams={[{ id: 'stream-id', title: 'stream-title' }]}
      sendTelemetry={() => {}}
      onChange={() => {}}
      currentUser={mockDefaultUser}
      validation={{ errors: {} }}
    />
  ),
}));

jest.mock('components/event-definitions/hooks/useEventDefinitionConfigFromLocalStorage');
jest.mock('routing/useLocation');
jest.mock('logic/telemetry/useSendTelemetry');
jest.mock('hooks/useScopePermissions');
jest.mock('hooks/useCurrentUser');
jest.mock('hooks/usePluginEntities');
jest.mock('components/event-definitions/hooks/useEventDefinitionMutations');

describe('EventDefinitionFormContainer', () => {
  beforeEach(() => {
    asMock(fetch).mockResolvedValue(mockEntityTypes);

    asMock(useLocation).mockImplementation(() => ({
      pathname: '/event-definitions',
      search: '',
      hash: '',
      state: null,
      key: 'mock-key',
    }));
    asMock(useSendTelemetry).mockImplementation(() => jest.fn());
    asMock(useCurrentUser).mockImplementation(() => mockDefaultUser);
    asMock(useEventDefinitionConfigFromLocalStorage).mockImplementation(() => ({
      hasLocalStorageConfig: false,
      configFromLocalStorage: undefined,
    }));
    asMock(useScopePermissions).mockImplementation(() => exampleEntityScopeMutable);
    asMock(useEventDefinitionMutations).mockReturnValue({
      createEventDefinition: jest.fn(),
    });
    asMock(usePluginEntities).mockImplementation(
      (entityKey) =>
        ({
          'views.components.eventProcedureSummary': [],
          'licenseCheck': [(_license: string) => ({ data: { valid: false } })],
        })[entityKey] ?? [],
    );
  });

  it('should render Event Details form enabled', async () => {
    render(<EventDefinitionFormContainer action="edit" eventDefinition={mockAggregationEventDefinition} />);

    const titles = await screen.findAllByText(/event details/i);
    titles.forEach((title) => expect(title).toBeInTheDocument());

    expect(screen.getByRole('textbox', { name: /^title/i })).toBeEnabled();
    expect(screen.getByRole('textbox', { name: /description/i })).toBeEnabled();
  });

  it('should render Event Details form disabled for immutable entities', async () => {
    asMock(useScopePermissions).mockImplementation(() => exampleEntityScopeImmutable);
    render(<EventDefinitionFormContainer action="edit" eventDefinition={mockAggregationEventDefinition} />);

    const titles = await screen.findAllByText(/event details/i);
    titles.forEach((title) => expect(title).toBeInTheDocument());

    expect(screen.getByRole('textbox', { name: /^title/i })).toHaveAttribute('readonly');
    expect(screen.getByRole('textbox', { name: /description/i })).toHaveAttribute('readonly');
  });

  it('should render Filters & Aggregation form enabled', async () => {
    render(<EventDefinitionFormContainer action="edit" eventDefinition={mockAggregationEventDefinition} />);
    const tab = await screen.findByRole('button', { name: /condition/i });
    await userEvent.click(tab);
    const conditionTypeSelect = await screen.findByLabelText('Condition Type');

    expect(conditionTypeSelect).toBeInTheDocument();
  });

  it('Filters & Aggregation should not be accessible for immutable entities', async () => {
    asMock(useScopePermissions).mockImplementation(() => exampleEntityScopeImmutable);
    render(<EventDefinitionFormContainer action="edit" eventDefinition={mockAggregationEventDefinition} />);

    const tab = await screen.findByRole('button', { name: /condition/i });
    await userEvent.click(tab);

    expect(screen.getByText(/cannot be edited/i)).toBeVisible();
  });

  it('should render Fields form enabled', async () => {
    render(<EventDefinitionFormContainer action="edit" eventDefinition={mockAggregationEventDefinition} />);

    const tab = await screen.findByRole('button', { name: /fields/i });
    await userEvent.click(tab);

    expect(screen.getByRole('button', { name: /add custom field/i })).toBeEnabled();
  });

  it('Fields should not be accessible for immutable entities', async () => {
    asMock(useScopePermissions).mockImplementation(() => exampleEntityScopeImmutable);
    render(<EventDefinitionFormContainer action="edit" eventDefinition={mockAggregationEventDefinition} />);

    const tab = await screen.findByRole('button', { name: /fields/i });
    await userEvent.click(tab);

    expect(screen.getByText(/cannot be edited/i)).toBeVisible();
  });

  it('should render Notifications form enabled', async () => {
    render(<EventDefinitionFormContainer action="edit" eventDefinition={mockAggregationEventDefinition} />);

    const tab = await screen.findByRole('button', { name: /notifications/i });
    await userEvent.click(tab);

    expect(screen.getByRole('button', { name: /add notification/i })).toBeEnabled();
  });

  it('Notifications should be accessible for immutable entities', async () => {
    asMock(useScopePermissions).mockImplementation(() => exampleEntityScopeImmutable);
    render(<EventDefinitionFormContainer action="edit" eventDefinition={mockAggregationEventDefinition} />);

    const tab = await screen.findByRole('button', { name: /notification/i });
    await userEvent.click(tab);

    expect(screen.getByRole('button', { name: /add notification/i })).toBeEnabled();
  });

  it('should be able to add notifications', async () => {
    render(<EventDefinitionFormContainer action="edit" eventDefinition={mockAggregationEventDefinition} />);

    const tab = await screen.findByRole('button', { name: /notification/i });
    await userEvent.click(tab);
    const addNotificationButton = screen.getByRole('button', { name: /add notification/i });

    expect(addNotificationButton).toBeEnabled();

    await userEvent.click(addNotificationButton);
    await userEvent.type(screen.getByText(/select notification/i), 'mock-notification-title{enter}');
    await userEvent.click(screen.getByRole('button', { name: /add notification/i }));

    expect(screen.getByText(/mock-notification-title/i)).toBeVisible();
  });

  it('should be able to add notifications to immutable entities', async () => {
    asMock(useScopePermissions).mockImplementation(() => exampleEntityScopeImmutable);
    render(<EventDefinitionFormContainer action="edit" eventDefinition={mockAggregationEventDefinition} />);

    const tab = await screen.findByRole('button', { name: /notification/i });
    await userEvent.click(tab);
    const addNotificationButton = screen.getByRole('button', { name: /add notification/i });

    expect(addNotificationButton).toBeEnabled();

    await userEvent.click(addNotificationButton);
    await userEvent.type(screen.getByText(/select notification/i), 'mock-notification-title{enter}');
    await userEvent.click(screen.getByRole('button', { name: /add notification/i }));

    expect(screen.getByText(/mock-notification-title/i)).toBeVisible();
  });

  it('should show summary with update action on edit', async () => {
    render(<EventDefinitionFormContainer action="edit" eventDefinition={mockAggregationEventDefinition} />);

    const tab = await screen.findByRole('button', { name: /^summary$/i });
    await userEvent.click(tab);

    expect(screen.getByRole('button', { name: /update event definition/i })).toBeVisible();
  });

  it('disables the create button while saving and re-enables it when saving fails', async () => {
    let rejectCreate: (error: unknown) => void;
    const createEventDefinition = jest.fn(
      () =>
        new Promise<EventDefinition>((_resolve, reject) => {
          rejectCreate = reject;
        }),
    );
    asMock(useEventDefinitionMutations).mockReturnValue({
      createEventDefinition,
    });

    render(
      <EventDefinitionFormContainer
        action="create"
        eventDefinition={mockAggregationEventDefinition}
        onSubmit={jest.fn()}
      />,
    );

    await userEvent.click(await screen.findByRole('button', { name: /^summary$/i }));
    await userEvent.dblClick(await screen.findByRole('button', { name: /create event definition/i }));

    const createButton = await screen.findByRole('button', { name: /create event definition/i });

    expect(createButton).toBeDisabled();
    expect(screen.getByRole('button', { name: /cancel/i })).toBeDisabled();
    expect(screen.getByRole('button', { name: /^summary$/i })).toHaveStyle('pointer-events: none');

    await userEvent.click(createButton);

    expect(createEventDefinition).toHaveBeenCalledTimes(1);

    act(() => rejectCreate({ status: 400, additional: { body: { failed: true, errors: {} } } }));

    expect(await screen.findByRole('button', { name: /create event definition/i })).toBeEnabled();
    expect(screen.getByRole('button', { name: /cancel/i })).toBeEnabled();
    expect(screen.getByRole('button', { name: /^summary$/i })).not.toHaveStyle('pointer-events: none');
  });

  it('re-enables the update button and shows an error when the update handler throws synchronously', async () => {
    const notifyError = jest.spyOn(UserNotification, 'error').mockImplementation(() => {});

    try {
      render(<EventDefinitionFormContainer action="edit" eventDefinition={mockAggregationEventDefinition} />);

      await userEvent.click(await screen.findByRole('button', { name: /^summary$/i }));

      asMock(fetch).mockImplementation((method: string) => {
        if (method === 'PUT') {
          throw new Error('boom');
        }

        return Promise.resolve(mockEntityTypes);
      });

      await userEvent.click(await screen.findByRole('button', { name: /update event definition/i }));

      expect(await screen.findByRole('button', { name: /update event definition/i })).toBeEnabled();
      expect(fetch).toHaveBeenCalledWith('PUT', expect.anything(), expect.anything());
      expect(notifyError).toHaveBeenCalledTimes(1);
    } finally {
      notifyError.mockRestore();
    }
  });

  it('ignores cancel and step changes while saving, even with custom form controls', async () => {
    let rejectCreate: (error: unknown) => void;
    const createEventDefinition = jest.fn(
      () =>
        new Promise<EventDefinition>((_resolve, reject) => {
          rejectCreate = reject;
        }),
    );
    asMock(useEventDefinitionMutations).mockReturnValue({
      createEventDefinition,
    });
    const onCancel = jest.fn();
    const onChangeStep = jest.fn();
    const AlwaysEnabledControls = ({
      onCancel: cancel,
      onSubmit,
      onOpenPrevPage,
      isSubmitting,
    }: EventDefinitionFormControlsProps) => (
      <>
        <span>{isSubmitting ? 'Saving' : 'Idle'}</span>
        <button type="button" onClick={cancel}>
          Custom Cancel
        </button>
        <button type="button" onClick={onOpenPrevPage}>
          Custom Previous
        </button>
        <button type="button" onClick={onSubmit}>
          Custom Submit
        </button>
      </>
    );

    render(
      <EventDefinitionFormContainer
        action="create"
        eventDefinition={mockAggregationEventDefinition}
        onSubmit={jest.fn()}
        onCancel={onCancel}
        onChangeStep={onChangeStep}
        formControls={AlwaysEnabledControls}
      />,
    );

    await userEvent.click(await screen.findByRole('button', { name: /custom submit/i }));
    await userEvent.click(screen.getByRole('button', { name: /custom cancel/i }));
    await userEvent.click(screen.getByRole('button', { name: /custom previous/i }));

    expect(onCancel).not.toHaveBeenCalled();
    expect(onChangeStep).not.toHaveBeenCalled();

    act(() => rejectCreate({ status: 400, additional: { body: { failed: true, errors: {} } } }));
    await screen.findByText('Idle');
    await userEvent.click(screen.getByRole('button', { name: /custom cancel/i }));

    expect(onCancel).toHaveBeenCalledTimes(1);
  });
});
