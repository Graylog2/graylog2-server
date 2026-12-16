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
import { render, screen, waitFor } from 'wrappedTestingLibrary';
import userEvent from '@testing-library/user-event';

import { SystemClusterConfig } from '@graylog/server-api';

import asMock from 'helpers/mocking/AsMock';
import readClusterConfig from 'logic/cluster-config/readClusterConfig';
import useSendTelemetry from 'logic/telemetry/useSendTelemetry';

import CertificateRenewalPolicyConfig from './CertificateRenewalPolicyConfig';

jest.mock('logic/cluster-config/readClusterConfig');
jest.mock('logic/telemetry/useSendTelemetry');
jest.mock('@graylog/server-api', () => ({
  SystemClusterConfig: { update: jest.fn() },
}));

describe('CertificateRenewalPolicyConfig', () => {
  beforeEach(() => {
    asMock(useSendTelemetry).mockReturnValue(jest.fn());
  });

  it('offers to create a policy when none was saved', async () => {
    asMock(readClusterConfig).mockResolvedValue(null);

    render(<CertificateRenewalPolicyConfig />);

    await screen.findByRole('button', { name: /configure certificate renewal policy/i });
  });

  it('shows an error and no create button when loading the policy fails', async () => {
    asMock(readClusterConfig).mockRejectedValue(new Error('Boom'));

    render(<CertificateRenewalPolicyConfig />);

    await screen.findByText(/Could not load the certificate renewal policy. Boom/);

    expect(screen.queryByRole('button', { name: /configure certificate renewal policy/i })).not.toBeInTheDocument();
  });

  it('saves the policy and closes the modal', async () => {
    asMock(readClusterConfig).mockResolvedValue({ mode: 'MANUAL', certificate_lifetime: 'P30D' });
    asMock(SystemClusterConfig.update).mockResolvedValue({});

    render(<CertificateRenewalPolicyConfig />);

    await userEvent.click(await screen.findByRole('button', { name: /edit configuration/i }));
    await userEvent.click(await screen.findByRole('button', { name: /update configuration/i }));

    await waitFor(() =>
      expect(SystemClusterConfig.update).toHaveBeenCalledWith('org.graylog2.plugin.certificates.RenewalPolicy', {
        mode: 'MANUAL',
        certificate_lifetime: 'P30D',
      }),
    );
    await waitFor(() =>
      expect(screen.queryByRole('button', { name: /update configuration/i })).not.toBeInTheDocument(),
    );
  });
});
