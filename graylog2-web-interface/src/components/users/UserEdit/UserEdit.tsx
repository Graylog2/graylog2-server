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
import { useState } from 'react';
import pick from 'lodash/pick';
import { useQueryClient } from '@tanstack/react-query';

import UsersDomain from 'domainActions/users/UsersDomain';
import { saveUserPreferences, type PreferencesUpdateMap } from 'api/preferences';
import useCurrentUser from 'hooks/useCurrentUser';
import { Col, Row, SegmentedControl, Alert } from 'components/bootstrap';
import { Spinner, IfPermitted } from 'components/common';
import SectionComponent from 'components/common/Section/SectionComponent';
import type User from 'logic/users/User';
import CurrentUser from 'logic/users/CurrentUser';
import TelemetrySettingsConfig from 'logic/telemetry/TelemetrySettingsConfig';
import type { UserUpdate } from 'hooks/useUsers';
import { USERS_QUERY_KEY } from 'hooks/useUsers';
import type Routes from 'routing/Routes';
import useQuery from 'routing/useQuery';
import useHistory from 'routing/useHistory';

import ReadOnlyWarning from './ReadOnlyWarning';
import SettingsSection from './SettingsSection';
import PasswordSection from './PasswordSection';
import ProfileSection from './ProfileSection';
import PreferencesSection from './PreferencesSection';
import RolesSection from './RolesSection';
import TeamsSection from './TeamsSection';

import type { UserSegment } from '../UserDetails/UserDetails';
import { editableUserSegments } from '../UserDetails/UserDetails';
import PermissionsUpdateInfo from '../PermissionsUpdateInfo';

type Props = {
  user: User;
};

// Names of the tabs in the URL (`?segment=preferences`), so each tab can be linked to.
type SegmentParam = Parameters<typeof Routes.SYSTEM.USERS.edit>[1];
const SEGMENT_PARAMS: Record<string, SegmentParam> = {
  profile: 'profile',
  settings_preferences: 'preferences',
  teams_roles: 'teams_roles',
};
const segmentFromParam = (param: unknown): UserSegment =>
  (Object.keys(SEGMENT_PARAMS).find((segment) => SEGMENT_PARAMS[segment] === param) as UserSegment) ?? 'profile';

const UserEdit = ({ user }: Props) => {
  const currentUser = useCurrentUser();
  const queryClient = useQueryClient();
  const { segment: segmentParam } = useQuery();
  const history = useHistory();
  const selectedSegment = segmentFromParam(segmentParam);
  // Only the query changes, so the page stays where it is.
  const setSelectedSegment = (segment: UserSegment) => history.replace(`?segment=${SEGMENT_PARAMS[segment]}`);
  const [isUpdating, setIsUpdating] = useState(false);

  const updateUser = (data: UserUpdate) => {
    setIsUpdating(true);

    // Only send the data of the updated section. The exceptions are timezone and startpage: the backend treats
    // missing timezone and startpage values as null and clears them, so we always send the current values.
    return UsersDomain.update(user.id, { ...pick(user.toJSON(), ['timezone', 'startpage']), ...data }, user.fullName)
      .then(() => {
        if (user.id === currentUser?.id) {
          CurrentUser.reload();
        }

        // Reload the edited user so the sections show the saved values (e.g. after switching tabs) and following
        // updates don't send stale timezone and startpage values. We return the promise so the update only finishes
        // once the reloaded user is fetched. Until then, the submitting section is busy and switching to other
        // sections is disabled, so no section can submit stale data in the meantime.
        return queryClient.invalidateQueries({ queryKey: [...USERS_QUERY_KEY, user.id] });
      })
      .finally(() => setIsUpdating(false));
  };

  // Reload the edited user after saving, otherwise the preferences section shows the old values after switching
  // sections. The save only finishes once the reloaded user is fetched.
  const updatePreferences = (data: PreferencesUpdateMap) => {
    setIsUpdating(true);

    return saveUserPreferences(user.username, data)
      .then(() => queryClient.invalidateQueries({ queryKey: [...USERS_QUERY_KEY, user.id] }))
      .finally(() => setIsUpdating(false));
  };

  if (!user) {
    return <Spinner />;
  }

  if (user.readOnly) {
    return <ReadOnlyWarning fullName={user.fullName} />;
  }

  return (
    <Row className="content">
      <Col md={12}>
        <SegmentedControl<UserSegment>
          data={editableUserSegments}
          value={selectedSegment}
          onChange={setSelectedSegment}
          disabled={isUpdating}
        />
      </Col>
      <Col md={12}>
        <IfPermitted permissions={`users:edit:${user.username}`}>
          {selectedSegment === 'profile' && (
            <>
              {user.external && (
                <SectionComponent title="External User">
                  <Alert bsStyle="warning">
                    This user was synced from an external server, therefore neither the profile nor the password can be
                    changed. Please contact your administrator for more information.
                  </Alert>
                </SectionComponent>
              )}
              {!user.external && <ProfileSection user={user} onSubmit={(data) => updateUser(data)} />}
              <IfPermitted permissions={`users:passwordchange:${user.username}`}>
                {!user.external && <PasswordSection user={user} />}
              </IfPermitted>
            </>
          )}
          {selectedSegment === 'settings_preferences' && (
            <>
              <SettingsSection user={user} onSubmit={(data) => updateUser(data)} />
              <PreferencesSection user={user} onSubmit={updatePreferences} />
              {currentUser.id === user.id && <TelemetrySettingsConfig />}
            </>
          )}
        </IfPermitted>

        {selectedSegment === 'teams_roles' && (
          <>
            <PermissionsUpdateInfo />
            <IfPermitted permissions={`users:rolesedit:${user.username}`}>
              <RolesSection user={user} onSubmit={(data) => updateUser(data)} />
            </IfPermitted>
            <IfPermitted permissions="team:edit">
              <TeamsSection user={user} />
            </IfPermitted>
          </>
        )}
      </Col>
    </Row>
  );
};

export default UserEdit;
