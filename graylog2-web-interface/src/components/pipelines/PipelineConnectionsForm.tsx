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
import React, { useMemo, useState } from 'react';

import { defaultCompare as naturalSort } from 'logic/DefaultCompare';
import { Link, SelectableList } from 'components/common';
import { ControlLabel, FormGroup, HelpBlock, Button, BootstrapModalForm } from 'components/bootstrap';
import Routes from 'routing/Routes';
import type { PipelineType } from 'components/pipelines/types';
import type { Stream } from 'logic/streams/types';
import type { PipelineConnectionsType } from 'hooks/usePipelineConnections';
import usePermissions from 'hooks/usePermissions';

type Props = {
  pipeline: PipelineType;
  connections: PipelineConnectionsType[];
  streams: Stream[];
  save: (newConnection, callback) => void;
  disableEdit: boolean;
};

type FormattedStream = {
  value: string;
  label: string;
};

const formatStreams = (streams: Stream[]): FormattedStream[] =>
  streams.map((s) => ({ value: s.id, label: s.title })).sort((s1, s2) => naturalSort(s1.label, s2.label));

const PipelineConnectionsForm = ({ pipeline, connections, streams, save, disableEdit }: Props) => {
  const { isPermitted } = usePermissions();
  const [showModal, setShowModal] = useState<boolean>(false);

  const initialStreamConnections = useMemo(
    () =>
      connections
        .filter((c) => c.pipeline_ids && c.pipeline_ids.includes(pipeline.id)) // Get connections for this pipeline
        .filter((c) => streams.some((s) => s.id === c.stream_id)) // Filter out deleted streams
        .map((c) => streams.find((s) => s.id === c.stream_id)),
    [pipeline, connections, streams],
  );

  const [connectedStreams, setConnectedStreams] = useState<FormattedStream[]>(formatStreams(initialStreamConnections));

  const notConnectedStreams = useMemo(
    () => streams.filter((s) => !connectedStreams.some((cs) => cs.value.toLowerCase() === s.id.toLowerCase())),
    [streams, connectedStreams],
  );

  const _openModal = () => {
    setConnectedStreams(formatStreams(initialStreamConnections));
    setShowModal(true);
  };

  const _onStreamsChange = (newStreams) => {
    setConnectedStreams(newStreams.sort((s1, s2) => naturalSort(s1.label, s2.label)));
  };

  const _closeModal = () => {
    setShowModal(false);
  };

  const _save = () => {
    const initialStreamIds = initialStreamConnections.map((stream) => stream.id);
    const selectedStreamIds = connectedStreams.map((cs) => cs.value);
    const newConnection = {
      pipeline: pipeline.id,
      connectStreams: selectedStreamIds.filter((streamId) => !initialStreamIds.includes(streamId)),
      disconnectStreams: initialStreamIds.filter((streamId) => !selectedStreamIds.includes(streamId)),
    };

    save(newConnection, _closeModal);
  };

  const streamsHelp = (
    <span>
      Select the streams you want to connect to this pipeline, or create one in the{' '}
      <Link to={Routes.STREAMS}>Streams page</Link>.
    </span>
  );

  return (
    <span>
      <Button disabled={!isPermitted('pipeline_connection:edit') || disableEdit} onClick={_openModal} bsStyle="info">
        <span>Edit connections</span>
      </Button>
      <BootstrapModalForm
        show={showModal}
        title={
          <span>
            Edit connections for <em>{pipeline.title}</em>
          </span>
        }
        data-telemetry-title="Edit connections for pipeline"
        onSubmitForm={_save}
        onCancel={_closeModal}
        submitButtonText="Update connections">
        <fieldset>
          <FormGroup id="streamsConnections">
            <ControlLabel>Streams</ControlLabel>
            <SelectableList
              options={formatStreams(notConnectedStreams)}
              onChange={_onStreamsChange}
              selectedOptionsType="object"
              selectedOptions={connectedStreams}
            />
            <HelpBlock>{streamsHelp}</HelpBlock>
          </FormGroup>
        </fieldset>
      </BootstrapModalForm>
    </span>
  );
};

export default PipelineConnectionsForm;
