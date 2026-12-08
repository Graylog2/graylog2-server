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
import React, { useState } from 'react';
import cloneDeep from 'lodash/cloneDeep';

import { Row, Col, Button } from 'components/bootstrap';
import { getValueFromInput } from 'util/FormsUtils';
import type { PipelineType } from 'components/pipelines/types';
import { DEFAULT_PIPELINE } from 'components/pipelines/types';
import { FormSubmit, FormField } from 'components/common';
import usePermissions from 'hooks/usePermissions';

import BootstrapModalForm from '../bootstrap/BootstrapModalForm';

type Props = {
  pipeline?: PipelineType;
  create?: boolean;
  modal?: boolean;
  save: (pipeline: PipelineType, callback: () => void) => void;
  onCancel?: () => void;
  disableEdit?: boolean;
};

const PipelineForm = ({
  pipeline = DEFAULT_PIPELINE,
  create = false,
  modal = true,
  save,
  onCancel = () => {},
  disableEdit = false,
}: Props) => {
  const { isPermitted } = usePermissions();
  const [nextPipeline, setNextPipeline] = useState<PipelineType>(cloneDeep(pipeline));
  const [showModal, setShowModal] = useState<boolean>(false);

  const _openModal = () => {
    setNextPipeline(cloneDeep(pipeline));
    setShowModal(true);
  };

  const _onChange = ({ target }: React.ChangeEvent<HTMLInputElement>) => {
    setNextPipeline((currentPipeline) => ({ ...currentPipeline, [target.name]: getValueFromInput(target) }));
  };

  const _closeModal = () => {
    setShowModal(false);
  };

  const _onSaved = () => {
    _closeModal();

    if (create) {
      setNextPipeline(cloneDeep(pipeline));
    }
  };

  const _handleSubmit = (event: React.FormEvent) => {
    if (event) {
      event.preventDefault();
    }

    save(
      create ? nextPipeline : { ...pipeline, title: nextPipeline.title, description: nextPipeline.description },
      _onSaved,
    );
  };

  const content = (
    <fieldset>
      <FormField
        type="text"
        id="title"
        name="title"
        label="Title"
        required
        onChange={_onChange}
        help="Pipeline name."
        value={nextPipeline.title}
      />

      <FormField
        type="text"
        id="description"
        name="description"
        label="Description"
        onChange={_onChange}
        help="Pipeline description."
        value={nextPipeline.description}
      />
    </fieldset>
  );

  if (modal) {
    return (
      <span>
        <Button disabled={!isPermitted('pipeline:edit') || disableEdit} onClick={_openModal} bsStyle="primary">
          {create ? 'Add new pipeline' : 'Edit pipeline details'}
        </Button>
        <BootstrapModalForm
          show={showModal}
          title={`${create ? 'Add new' : 'Edit'} pipeline ${nextPipeline.title}`}
          data-telemetry-title={`${create ? 'Add new' : 'Edit'} pipeline`}
          onSubmitForm={_handleSubmit}
          onCancel={_closeModal}
          submitButtonText={create ? 'Add pipeline' : 'Update pipeline'}>
          {content}
        </BootstrapModalForm>
      </span>
    );
  }

  return (
    <form onSubmit={_handleSubmit}>
      {content}
      <Row>
        <Col md={12}>
          <FormSubmit submitButtonText={create ? 'Create pipeline' : 'Update pipeline'} onCancel={onCancel} />
        </Col>
      </Row>
    </form>
  );
};

export default PipelineForm;
