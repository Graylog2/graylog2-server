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
import * as Immutable from 'immutable';
import { act, render, screen } from 'wrappedTestingLibrary';
import userEvent from '@testing-library/user-event';
import { defaultUser as mockDefaultUser } from 'defaultMockValues';

import { EventsEntityTypes } from '@graylog/server-api';

import selectEvent from 'helpers/selectEvent';
import EntityShareDomain from 'domainActions/permissions/EntityShareDomain';
import { createEntityShareState, everyone, viewer } from 'fixtures/entityShareState';
import useLocation from 'routing/useLocation';
import useSendTelemetry from 'logic/telemetry/useSendTelemetry';
import { asMock } from 'helpers/mocking';
import { simpleEventDefinition as mockEventDefinition } from 'fixtures/eventDefinition';
import useScopePermissions from 'hooks/useScopePermissions';
import useCurrentUser from 'hooks/useCurrentUser';
import usePluginEntities from 'hooks/usePluginEntities';
import useEventDefinitionConfigFromLocalStorage from 'components/event-definitions/hooks/useEventDefinitionConfigFromLocalStorage';
import useEventDefinitionMutations from 'components/event-definitions/hooks/useEventDefinitionMutations';
import { updateEventDefinition } from 'components/event-definitions/hooks/useEventDefinitions';
import UserNotification from 'util/UserNotification';
import { SYSTEM_EVENT_DEFINITION_TYPE as mockSYSTEM_EVENT_DEFINITION_TYPE } from 'components/event-definitions/constants';
import type { PermissionsByScopeReturnType } from 'hooks/useScopePermissions';
import type { GenericEntityType } from 'logic/lookup-tables/types';
import type { EventNotification } from 'components/event-notifications/hooks/useEventNotifications';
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

jest.mock('logic/rest/FetchProvider', () => {
  const mockFetch = jest.fn(() => Promise.resolve({}));
  const MockBuilder = () => ({ json: () => ({ build: () => Promise.resolve({}) }) });

  return { __esModule: true, default: mockFetch, Builder: MockBuilder };
});

jest.mock('@graylog/server-api', () => ({
  ...jest.requireActual('@graylog/server-api'),
  EventsEntityTypes: { all: jest.fn() },
}));

jest.mock('util/UserNotification', () => ({ error: jest.fn(), success: jest.fn() }));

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

const mockEventNotifications: Array<EventNotification> = [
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

jest.mock('components/event-notifications/hooks/useEventNotifications', () => ({
  ...jest.requireActual('components/event-notifications/hooks/useEventNotifications'),
  fetchAllEventNotifications: jest.fn(() => Promise.resolve({ notifications: mockEventNotifications })),
  // The container reads notifications through useEventNotifications(). The hook's queryFn closes
  // over the module-local fetchAllEventNotifications, so overriding the export above is not enough
  // to feed it mock data; mock the hook directly with the react-query result shape it returns.
  useEventNotifications: jest.fn(() => ({
    data: { notifications: mockEventNotifications },
    isLoading: false,
  })),
}));

jest.mock('logic/cluster-config/readClusterConfig', () =>
  jest.fn((configClass: string) =>
    Promise.resolve(
      configClass === 'org.graylog.events.configuration.EventsConfiguration'
        ? {
            events_catchup_window: 3600000,
            events_notification_default_backlog: 50,
            events_notification_retry_period: 300000,
            events_notification_tcp_keepalive: false,
            events_search_timeout: 60000,
          }
        : null,
    ),
  ),
);

jest.mock('logic/users/CurrentUser', () => ({
  __esModule: true,
  default: jest
    .requireActual('helpers/mocking')
    .ExternalStoreMock(() => ({ currentUser: mockDefaultUser.toJSON() }), { reload: jest.fn(() => Promise.resolve()) }),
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

jest.mock('domainActions/permissions/EntityShareDomain');

// Rendered once the form is dirty and relies on `useBlocker`, which needs a data router.
jest.mock('components/common/ConfirmLeaveDialog', () => () => null);

jest.mock('components/event-definitions/hooks/useEventDefinitionConfigFromLocalStorage');
jest.mock('routing/useLocation');
jest.mock('logic/telemetry/useSendTelemetry');
jest.mock('hooks/useScopePermissions');
jest.mock('hooks/useCurrentUser');
jest.mock('hooks/usePluginEntities');
jest.mock('components/event-definitions/hooks/useEventDefinitionMutations');

jest.mock('components/event-definitions/hooks/useEventDefinitions', () => {
  const actual = jest.requireActual('components/event-definitions/hooks/useEventDefinitions');

  return {
    ...actual,
    updateEventDefinition: jest.fn((...args: Parameters<typeof actual.updateEventDefinition>) =>
      actual.updateEventDefinition(...args),
    ),
  };
});

describe('EventDefinitionFormContainer', () => {
  beforeEach(() => {
    asMock(EventsEntityTypes.all).mockResolvedValue(mockEntityTypes);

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
      enableEventDefinition: jest.fn(),
      deleteEventDefinition: jest.fn(),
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

  it('should render Additional Details form enabled', async () => {
    render(<EventDefinitionFormContainer action="edit" eventDefinition={mockAggregationEventDefinition} />);

    const tab = await screen.findByRole('button', { name: /additional details/i });
    await userEvent.click(tab);

    expect(screen.getByRole('button', { name: /add custom field/i })).toBeEnabled();
  });

  it('Additional Details should not be accessible for immutable entities', async () => {
    asMock(useScopePermissions).mockImplementation(() => exampleEntityScopeImmutable);
    render(<EventDefinitionFormContainer action="edit" eventDefinition={mockAggregationEventDefinition} />);

    const tab = await screen.findByRole('button', { name: /additional details/i });
    await userEvent.click(tab);

    expect(screen.getByText(/cannot be edited/i)).toBeVisible();
  });

  it('labels the step "Additional Details" rather than the legacy "Fields"', async () => {
    render(<EventDefinitionFormContainer action="edit" eventDefinition={mockAggregationEventDefinition} />);

    expect(await screen.findByRole('button', { name: /additional details/i })).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: /^fields$/i })).not.toBeInTheDocument();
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

  it('drops the save error of an edited condition field and keeps the others', async () => {
    asMock(useEventDefinitionMutations).mockReturnValue({
      createEventDefinition: jest.fn(() =>
        Promise.reject({
          status: 400,
          additional: {
            body: {
              failed: true,
              errors: {
                search_within_ms: ['Search within must be greater than 0.'],
                series: ['Series is required.'],
              },
            },
          },
        }),
      ),
      enableEventDefinition: jest.fn(),
      deleteEventDefinition: jest.fn(),
    });
    const StubConditionForm = ({
      eventDefinition,
      onChange,
    }: {
      eventDefinition: EventDefinition;
      onChange: (key: string, value: unknown) => void;
    }) => (
      <button type="button" onClick={() => onChange('config', { ...eventDefinition.config, search_within_ms: 300000 })}>
        Change search window
      </button>
    );
    asMock(usePluginEntities).mockImplementation(
      (entityKey) =>
        ({
          eventDefinitionTypes: [
            {
              type: 'aggregation-v1',
              displayName: 'Filter & Aggregation',
              useCondition: () => true,
              formComponent: StubConditionForm,
            },
          ],
          'views.components.eventProcedureSummary': [],
          'licenseCheck': [(_license: string) => ({ data: { valid: false } })],
        })[entityKey] ?? [],
    );
    render(<EventDefinitionFormContainer action="create" eventDefinition={mockAggregationEventDefinition} />);

    await userEvent.click(await screen.findByRole('button', { name: /^summary$/i }));
    await userEvent.click(await screen.findByRole('button', { name: /create event definition/i }));

    await screen.findByText('Search within must be greater than 0.');
    screen.getByText('Series is required.');

    await userEvent.click(await screen.findByRole('button', { name: /condition/i }));
    await userEvent.click(await screen.findByRole('button', { name: 'Change search window' }));
    await userEvent.click(await screen.findByRole('button', { name: /^summary$/i }));

    await screen.findByText('Series is required.');

    expect(screen.queryByText('Search within must be greater than 0.')).not.toBeInTheDocument();
  });

  it('keeps the selected collaborators when navigating away from and back to the Share step', async () => {
    // Mirrors the server: the prepared state reflects exactly the capabilities that were sent.
    asMock(EntityShareDomain.prepareCreate).mockImplementation((_type, _title, payload?: any) =>
      Promise.resolve(
        createEntityShareState
          .toBuilder()
          .selectedGranteeCapabilities(payload?.selected_grantee_capabilities ?? Immutable.Map())
          .build(),
      ),
    );

    render(<EventDefinitionFormContainer action="create" eventDefinition={mockAggregationEventDefinition} />);

    await userEvent.click(await screen.findByRole('button', { name: /^share$/i }));

    await selectEvent.chooseOption('Search for users and teams', everyone.title);
    await selectEvent.chooseOption('Select a capability', viewer.title);
    await userEvent.click(await screen.findByRole('button', { name: /add collaborator/i }));

    expect(await screen.findByText(everyone.title)).toBeVisible();

    await userEvent.click(await screen.findByRole('button', { name: /^summary$/i }));
    await userEvent.click(await screen.findByRole('button', { name: /^share$/i }));

    expect(await screen.findByText(everyone.title)).toBeVisible();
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
      enableEventDefinition: jest.fn(),
      deleteEventDefinition: jest.fn(),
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

    const creatingButton = await screen.findByRole('button', { name: /creating/i });

    expect(creatingButton).toBeDisabled();
    expect(screen.getByRole('button', { name: /cancel/i })).toBeDisabled();
    expect(screen.getByRole('button', { name: /^summary$/i })).toBeDisabled();

    await userEvent.click(creatingButton);

    expect(createEventDefinition).toHaveBeenCalledTimes(1);

    act(() => rejectCreate({ status: 400, additional: { body: { failed: true, errors: {} } } }));

    expect(await screen.findByRole('button', { name: /create event definition/i })).toBeEnabled();
    expect(screen.getByRole('button', { name: /cancel/i })).toBeEnabled();
    expect(screen.getByRole('button', { name: /^summary$/i })).toBeEnabled();
  });

  it('re-enables the update button and shows an error when updating throws synchronously', async () => {
    const notifyError = jest.spyOn(UserNotification, 'error').mockImplementation(() => {});
    asMock(updateEventDefinition).mockImplementationOnce(() => {
      throw new Error('boom');
    });

    try {
      render(<EventDefinitionFormContainer action="edit" eventDefinition={mockAggregationEventDefinition} />);

      await userEvent.click(await screen.findByRole('button', { name: /^summary$/i }));
      await userEvent.click(await screen.findByRole('button', { name: /update event definition/i }));

      expect(notifyError).toHaveBeenCalledTimes(1);
      expect(await screen.findByRole('button', { name: /update event definition/i })).toBeEnabled();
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
      enableEventDefinition: jest.fn(),
      deleteEventDefinition: jest.fn(),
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
