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
import { useEffect, useMemo, useState } from 'react';
import cloneDeep from 'lodash/cloneDeep';
import groupBy from 'lodash/groupBy';

import { SystemCatalog } from '@graylog/server-api';

import { LinkContainer, DocumentTitle, PageHeader } from 'components/common';
import Routes from 'routing/Routes';
import { Button } from 'components/bootstrap';
import UserNotification from 'util/UserNotification';
import ValueReferenceData from 'util/ValueReferenceData';
import ContentPackEdit from 'components/content-packs/ContentPackEdit';
import Entity from 'logic/content-packs/Entity';
import EntityIndex from 'logic/content-packs/EntityIndex';
import { createContentPack } from 'hooks/useContentPackMutations';
import useParams from 'routing/useParams';
import useHistory from 'routing/useHistory';
import useProductName from 'brand-customization/useProductName';
import useContentPackRevisions from 'components/content-packs/hooks/useContentPackRevisions';
import MarketplaceLink from 'components/support/MarketplaceLink';
import useEntityIndex from 'components/content-packs/hooks/useEntityIndex';
import useContentPackInstallations from 'components/content-packs/hooks/useContentPackInstallations';
import { pairEntities } from 'logic/content-packs/pairEntities';

const EditContentPackPage = () => {
  const productName = useProductName();
  const { entityIndex } = useEntityIndex();
  const { contentPackId, contentPackRev } = useParams<{ contentPackId: string; contentPackRev: string }>();
  const history = useHistory();
  const [selectedEntities, setSelectedEntities] = useState({});
  const [appliedParameter, setAppliedParameter] = useState({});
  const [contentPack, setContentPack] = useState(undefined);
  const [contentPackEntities, setContentPackEntities] = useState(undefined);
  const [fetchedEntities, setFetchedEntities] = useState(undefined);
  const { data: revisionData } = useContentPackRevisions(contentPackId);
  const { data: installationsData } = useContentPackInstallations(contentPackId);
  const entityPairs =
    contentPackEntities && entityIndex
      ? pairEntities(
          contentPackEntities,
          entityIndex,
          installationsData?.installations ?? [],
          parseInt(contentPackRev, 10),
        )
      : [];

  useEffect(() => {
    if (!revisionData) return;

    const { contentPackRevisions } = revisionData;
    const newContentPack = contentPackRevisions.createNewVersionFromRev(contentPackRev);

    // eslint-disable-next-line react-hooks/set-state-in-effect
    setContentPack(newContentPack);
    setContentPackEntities(cloneDeep(newContentPack.entities));
  }, [revisionData, contentPackRev]);

  const entityCatalog = useMemo(() => {
    if (!contentPackEntities || !entityIndex) {
      return {};
    }

    const groupedContentPackEntities = groupBy(contentPackEntities, 'type.name');

    return Object.fromEntries(
      Object.keys(entityIndex).map((entityType) => [
        entityType,
        entityIndex[entityType].concat(groupedContentPackEntities[entityType] || []),
      ]),
    );
  }, [entityIndex, contentPackEntities]);

  /*
   * Keyed on the revision's entities rather than `contentPack`, which changes on every field edit and would
   * otherwise reset the user's selection.
   */
  useEffect(() => {
    if (!contentPackEntities || !entityIndex) {
      return;
    }

    const newSelectedEntities = contentPackEntities.reduce((result, entity) => {
      if (
        entityCatalog[entity.type.name] &&
        entityCatalog[entity.type.name].findIndex((fetchedEntity) => fetchedEntity.id === entity.id) >= 0
      ) {
        const newResult = result;

        newResult[entity.type.name] = result[entity.type.name] || [];
        newResult[entity.type.name].push(entity);

        return newResult;
      }

      return result;
    }, {});

    // eslint-disable-next-line react-hooks/set-state-in-effect
    setSelectedEntities(newSelectedEntities);
  }, [contentPackEntities, entityCatalog, entityIndex]);

  useEffect(() => {
    if (!contentPackEntities) {
      return;
    }

    const newAppliedParameter = contentPackEntities.reduce((result, entity) => {
      const entityData = new ValueReferenceData(entity.data);
      const configPaths = entityData.getPaths();

      const paramMap = Object.keys(configPaths)
        .filter((path) => configPaths[path].isValueParameter())
        .map((path) => ({ configKey: path, paramName: configPaths[path].getValue(), readOnly: true }));
      const newResult = result;

      if (paramMap.length > 0) {
        newResult[entity.id] = paramMap;
      }

      return newResult;
    }, {});

    // eslint-disable-next-line react-hooks/set-state-in-effect
    setAppliedParameter(newAppliedParameter);
  }, [contentPackEntities]);

  const _onStateChanged = (newState) => {
    setContentPack(newState.contentPack || contentPack);
    setSelectedEntities(newState.selectedEntities || selectedEntities);
    setAppliedParameter(newState.appliedParameter || appliedParameter);
  };

  const _onSave = () => {
    createContentPack(contentPack.toJSON()).then(
      () => {
        UserNotification.success('Content pack imported successfully', 'Success!');
        history.push(Routes.SYSTEM.CONTENTPACKS.LIST);
      },
      (response) => {
        const message =
          'Error importing content pack, please ensure it is a valid JSON file. Check your ' +
          `${productName} server logs for more information.`;
        const title = 'Could not import content pack';
        let smallMessage = '';

        if (response.additional && response.additional.body && response.additional.body.message) {
          smallMessage = `<br /><small>${response.additional.body.message}</small>`;
        }

        UserNotification.error(message + smallMessage, title);
      },
    );
  };

  const _getEntities = (newSelectedEntities) => {
    const payload = Object.keys(newSelectedEntities)
      .reduce((acc, entityType) => acc.concat(newSelectedEntities[entityType]), [])
      .filter((e) => e instanceof EntityIndex)
      .map((entity) => entity.toJSON());

    SystemCatalog.resolveEntities({ entities: payload as any }).then((result: any) => {
      const selectedContentPackEntities = Object.keys(newSelectedEntities)
        .reduce((acc, entityType) => acc.concat(newSelectedEntities[entityType]), [])
        .filter((e) => e instanceof Entity);
      /* Mark entities from server */
      const entities = selectedContentPackEntities.concat(result.entities.map((e) => Entity.fromJSON(e, true)));
      const builtContentPack = contentPack.toBuilder().entities(entities).build();

      setContentPack(builtContentPack);
      setFetchedEntities(builtContentPack.entities);
    });
  };

  return (
    <DocumentTitle title="Content packs">
      <span>
        <PageHeader
          title="Edit content pack"
          topActions={
            <LinkContainer to={Routes.SYSTEM.CONTENTPACKS.LIST}>
              <Button bsStyle="default">Content Packs</Button>
            </LinkContainer>
          }>
          <span>
            Content packs accelerate the set up process for a specific data source. A content pack can include
            inputs/extractors, streams, and dashboards.
            <br />
            <MarketplaceLink prefix="Find more content packs in" />
          </span>
        </PageHeader>
        <ContentPackEdit
          contentPack={contentPack}
          onGetEntities={_getEntities}
          onStateChange={_onStateChanged}
          fetchedEntities={fetchedEntities}
          selectedEntities={selectedEntities}
          entityIndex={entityCatalog}
          entityPairs={entityPairs}
          appliedParameter={appliedParameter}
          edit
          onSave={_onSave}
        />
      </span>
    </DocumentTitle>
  );
};

export default EditContentPackPage;
