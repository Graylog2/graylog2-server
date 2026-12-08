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
import type * as Immutable from 'immutable';
import { Field, useFormikContext } from 'formik';
import { useQuery } from '@tanstack/react-query';
import styled from 'styled-components';
import type { Permission } from 'graylog-web-plugin/plugin';

import { getValuesFromGRN } from 'logic/permissions/GRN';
import { Button, Alert } from 'components/bootstrap';
import { FormField } from 'components/common';
import type SharedEntity from 'logic/permissions/SharedEntity';
import EntityShareDomain from 'domainActions/permissions/EntityShareDomain';
import Spinner from 'components/common/Spinner';
import Select from 'components/common/Select';
import useDashboards from 'views/components/dashboard/hooks/useDashboards';
import useStreams from 'components/streams/hooks/useStreams';
import useSavedSearches from 'views/hooks/useSavedSearches';
import type { SettingsFormValues } from 'components/users/UserEdit/SettingsSection';
// Checks the edited user's permissions, not the current user's.
// eslint-disable-next-line no-restricted-imports
import { hasAdminPermission, isAnyPermitted, isPermitted } from 'util/PermissionsMixin';
import usePluggableLicenseCheck from 'hooks/usePluggableLicenseCheck';

const Container = styled.div`
  display: flex;
  align-items: center;
  justify-content: space-between;
`;

const TypeSelect = styled(Select)`
  flex: 1;
  min-width: 200px;
  margin-right: 3px;
`;

const ValueSelect = styled(Select)`
  width: 400px;
`;

const ResetBtn = styled(Button)`
  margin-left: 5px;
`;

type Props = {
  userId: string;
  permissions: Immutable.List<string>;
};

type Option = {
  value: string;
  label: string;
};

// We cannot ask for all since the backend did not implement something like this. So for now its 10000.
const UNLIMITED_ENTITY_SHARE_REQ = { page: 1, perPage: 10000, query: '' };

const grnId = (grn) => getValuesFromGRN(grn).id;
const _grnOptionFormatter = ({ id, title }: SharedEntity): Option => ({ value: grnId(id), label: title });
const shareEntityTypes = ['dashboard', 'stream', 'search'];
const loadUserShares = (userId: string, entityType: string) =>
  EntityShareDomain.loadUserSharesPaginated(userId, {
    ...UNLIMITED_ENTITY_SHARE_REQ,
    additionalQueries: { entity_type: entityType },
  }).then(({ list }) => list.map(_grnOptionFormatter).toArray());
const mergeOptions = (...lists: Array<Option[]>) => [
  ...new Map(lists.flat().map((option) => [option.value, option])).values(),
];
const SECURITY_START_PAGE = 'graylog_security_welcome';
const SECURITY_READ_PERMISSION = 'graylog_security:read' as Permission;
const typeOptions = [
  { value: 'dashboard', label: 'Dashboard' },
  { value: 'stream', label: 'Stream' },
  { value: 'search', label: 'Search' },
];

const useStartPageOptions = (userId, permissions) => {
  const {
    values: { startpage },
  } = useFormikContext<SettingsFormValues>();
  const selectedUserIsAdmin = hasAdminPermission(permissions);
  const { data: userShares, isLoading: isLoadingUserShares } = useQuery({
    queryKey: ['users', userId, 'startpage', 'shares'],
    queryFn: () => Promise.all(shareEntityTypes.map((entityType) => loadUserShares(userId, entityType))),
    enabled: !selectedUserIsAdmin,
  });
  const [userDashboards, userStreams, userSearches] = userShares ?? [[], [], []];

  const { data: allDashboards, isInitialLoading: isLoadingAllDashboards } = useDashboards({
    query: '',
    page: 1,
    pageSize: 0,
    sort: { direction: 'asc', attributeId: 'title' },
    scope: 'read',
  });
  const { data: allStreams, isInitialLoading: isLoadingAllStreams } = useStreams({
    query: '',
    page: 1,
    pageSize: 0,
    sort: { direction: 'asc', attributeId: 'title' },
  });
  const { data: allSearches, isInitialLoading: isLoadingAllSearches } = useSavedSearches({
    query: '',
    page: 1,
    pageSize: 0,
    sort: { direction: 'asc', attributeId: 'title' },
  });
  const permittedDashboardsOptions = (allDashboards?.list ?? [])
    .filter(({ id }) => isAnyPermitted(permissions, [`view:read:${id}`, `dashboards:read:${id}`]))
    .map(({ id, title }) => ({ value: id, label: title }));
  const permittedStreamsOptions = (allStreams?.list ?? [])
    .filter(({ id }) => isPermitted(permissions, `streams:read:${id}`))
    .map(({ id, title }) => ({ value: id, label: title }));
  const permittedSearchesOptions = (allSearches?.list ?? [])
    .filter(({ id }) => isPermitted(permissions, `view:read:${id}`))
    .map(({ id, title }) => ({ value: id, label: title }));

  const prepareOptions = () => {
    if (!startpage) return [];

    switch (startpage?.type) {
      case 'dashboard':
        return mergeOptions(userDashboards, permittedDashboardsOptions);
      case 'search':
        return mergeOptions([{ value: 'default', label: 'New Search' }], userSearches, permittedSearchesOptions);
      case 'stream':
        return mergeOptions(userStreams, permittedStreamsOptions);
      default:
        return [];
    }
  };

  return {
    options: prepareOptions(),
    canReadSecurity: isPermitted(permissions, SECURITY_READ_PERMISSION),
    isLoading: isLoadingUserShares || isLoadingAllDashboards || isLoadingAllSearches || isLoadingAllStreams,
  };
};

const StartpageFormGroup = ({ userId, permissions }: Props) => {
  const {
    data: { valid: validSecurityLicense },
  } = usePluggableLicenseCheck('/license/security');
  const { options, canReadSecurity, isLoading } = useStartPageOptions(userId, permissions);
  const securityOverviewOption = { value: SECURITY_START_PAGE, label: 'Threat Coverage' };

  if (isLoading) {
    return <Spinner />;
  }

  return (
    <Field name="startpage">
      {({ field: { name, value, onChange }, meta }) => {
        const type = value?.type;
        const isSecurityStartPage = type === SECURITY_START_PAGE;
        const showSecurityOption = validSecurityLicense && (canReadSecurity || isSecurityStartPage);
        const isMissingPermission = isSecurityStartPage
          ? !canReadSecurity
          : value?.id && options.findIndex(({ value: v }) => v === value.id) < 0;

        const error = isMissingPermission ? (
          <Alert bsStyle="warning">User is missing permission for the configured page</Alert>
        ) : null;

        const resetBtn = value?.type ? (
          <ResetBtn onClick={() => onChange({ target: { name, value: null } })}>Reset</ResetBtn>
        ) : null;

        return (
          <FormField
            id="startpage"
            label="Start page"
            help="Select the page the user sees right after log in. Only entities are selectable which the user has permissions for."
            labelClassName="col-sm-3"
            wrapperClassName="col-sm-9"
            error={meta?.error}>
            <>
              <Container>
                <TypeSelect
                  options={showSecurityOption ? [...typeOptions, securityOverviewOption] : typeOptions}
                  placeholder="Select type"
                  onChange={(newType) => {
                    if (!newType) {
                      onChange({ target: { name, value: null } });
                    } else {
                      onChange({ target: { name, value: { type: newType, id: undefined } } });
                    }
                  }}
                  value={value?.type}
                />
                {!isSecurityStartPage && (
                  <ValueSelect
                    options={options}
                    placeholder={`Select ${value?.type ?? 'entity'}`}
                    onChange={(newId) => onChange({ target: { name, value: { type: type, id: newId } } })}
                    value={value?.id}
                  />
                )}
                {resetBtn}
              </Container>
              {error}
            </>
          </FormField>
        );
      }}
    </Field>
  );
};

export default StartpageFormGroup;
