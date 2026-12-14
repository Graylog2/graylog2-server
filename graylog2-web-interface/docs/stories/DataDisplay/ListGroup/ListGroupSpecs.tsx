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
import styled from 'styled-components';

import { ListGroup, ListGroupItem } from 'components/bootstrap';

import { Token } from '../../Foundation/shared';
import SpecGrid, { SpecCard, SpecPreview } from '../../Foundation/SpecGrid';

// Spec grid of the ListGroup page, see Foundation/SpecGrid.tsx.

const Frame = styled.div`
  width: 100%;
`;

const preview = (item: React.ReactNode) => (
  <SpecPreview $centered $height={60}>
    <Frame>
      <ListGroup>{item}</ListGroup>
    </Frame>
  </SpecPreview>
);

const ListGroupStatesSpec = () => (
  <SpecGrid minColumnWidth={200}>
    <SpecCard
      label={<Token>default</Token>}
      preview={preview(<ListGroupItem>Errors by source</ListGroupItem>)}
      title="Static">
      Without a click handler or a link, an item is plain text.
    </SpecCard>
    <SpecCard
      label={<Token>onClick / href</Token>}
      preview={preview(<ListGroupItem onClick={() => {}}>Errors by source</ListGroupItem>)}
      title="Interactive">
      Renders a button or a link. Hover and focus show a gray background.
    </SpecCard>
    <SpecCard
      label={<Token>active</Token>}
      preview={preview(
        <ListGroupItem active onClick={() => {}}>
          Errors by source
        </ListGroupItem>,
      )}
      title="Active">
      The selected item, e.g. the selected filter value.
    </SpecCard>
    <SpecCard
      label={<Token>disabled</Token>}
      preview={preview(
        <ListGroupItem disabled onClick={() => {}}>
          Errors by source
        </ListGroupItem>,
      )}
      title="Disabled">
      Can&apos;t be selected, e.g. the tab a widget is already on.
    </SpecCard>
  </SpecGrid>
);

export default ListGroupStatesSpec;
