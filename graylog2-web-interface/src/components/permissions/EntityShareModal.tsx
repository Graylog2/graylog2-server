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
import { useRef, useEffect, useState } from 'react';
import { useQueryClient } from '@tanstack/react-query';
import type { FormikProps } from 'formik';
import upperCase from 'lodash/upperCase';

import CurrentUser from 'logic/users/CurrentUser';
import EntityShareDomain from 'domainActions/permissions/EntityShareDomain';
import { createGRN } from 'logic/permissions/GRN';
import { Spinner } from 'components/common';
import useEntityShareState, { entityShareDetailsQueryKey, useSetEntityShareState } from 'hooks/useEntityShareState';
import type { EntitySharePayload } from 'actions/permissions/EntityShareActions';
import type SharedEntity from 'logic/permissions/SharedEntity';
import BootstrapModalConfirm from 'components/bootstrap/BootstrapModalConfirm';
import useSendTelemetry from 'logic/telemetry/useSendTelemetry';
import { TELEMETRY_EVENT_TYPE } from 'logic/telemetry/Constants';
import type { FormValues as GranteesSelectFormValues } from 'components/permissions/Grantee/GranteesSelector';

import EntityShareSettings from './EntityShareSettings';

type Props = {
  description: string;
  entityId: SharedEntity['id'];
  entityTitle: SharedEntity['title'];
  entityType: SharedEntity['type'];
  entityTypeTitle?: string | null | undefined;
  onClose: () => void;
  showShareableEntityURL?: boolean;
};

const EntityShareModal = ({
  description,
  entityId,
  entityType,
  entityTitle,
  entityTypeTitle = undefined,
  onClose,
  showShareableEntityURL = true,
}: Props) => {
  const entityGRN = createGRN(entityType, entityId);
  const { data: entityShareState } = useEntityShareState(entityGRN);
  const setEntityShareState = useSetEntityShareState();
  const queryClient = useQueryClient();
  const [disableSubmit, setDisableSubmit] = useState(entityShareState?.validationResults?.failed);
  const granteesSelectFormRef = useRef<FormikProps<GranteesSelectFormValues>>();
  const sendTelemetry = useSendTelemetry();

  useEffect(() => {
    EntityShareDomain.prepare(entityType, entityTitle, entityGRN).then((state) => {
      setEntityShareState(entityGRN, state);
    });
  }, [entityType, entityTitle, entityGRN, setEntityShareState]);

  const _handleSave = () => {
    setDisableSubmit(true);
    const selectedGranteeId = granteesSelectFormRef.current?.values?.granteeId;
    const payload: EntitySharePayload = {
      selected_grantee_capabilities: entityShareState.selectedGranteeCapabilities,
    };

    if (selectedGranteeId) {
      const selectedGrantee = entityShareState?.availableGrantees.find((grantee) => grantee.id === selectedGranteeId);

      if (
        // eslint-disable-next-line no-alert
        !window.confirm(
          `${selectedGrantee.title ? `"${selectedGrantee.title}"` : 'An entity (name not found)'} got selected but was never added as a collaborator. Do you want to continue anyway?`,
        )
      ) {
        setDisableSubmit(false);

        return;
      }
    }

    sendTelemetry(TELEMETRY_EVENT_TYPE.ENTITYSHARE?.[`ENTITY_${upperCase(entityType)}_SHARED`], {
      app_pathname: entityType,
    });

    EntityShareDomain.update(entityType, entityTitle, entityGRN, payload).then(
      async (state) => {
        setEntityShareState(entityGRN, state);
        CurrentUser.reload();
        const queryKey = entityShareDetailsQueryKey(entityGRN);

        // Invalidation alone can reuse a still-pending first fetch from before the save.
        await queryClient.cancelQueries({ queryKey });
        queryClient.invalidateQueries({ queryKey });
        onClose();
      },
      () => setDisableSubmit(false),
    );
  };

  return (
    <BootstrapModalConfirm
      isForm
      confirmButtonDisabled={disableSubmit}
      confirmButtonText="Update sharing"
      onConfirm={_handleSave}
      onCancel={onClose}
      showModal
      title={
        <>
          Sharing {entityTypeTitle ?? entityType}: <i>{entityTitle}</i>
        </>
      }>
      {entityShareState && entityShareState.entity === entityGRN ? (
        <EntityShareSettings
          description={description}
          entityGRN={entityGRN}
          entityType={entityType}
          entityTypeTitle={entityTypeTitle}
          entityTitle={entityTitle}
          entityShareState={entityShareState}
          granteesSelectFormRef={granteesSelectFormRef}
          setDisableSubmit={setDisableSubmit}
          showShareableEntityURL={showShareableEntityURL}
        />
      ) : (
        <Spinner />
      )}
    </BootstrapModalConfirm>
  );
};

export default EntityShareModal;
