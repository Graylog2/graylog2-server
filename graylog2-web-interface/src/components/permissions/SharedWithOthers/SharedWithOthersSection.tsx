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

import { Spinner } from 'components/common';
import { CAPABILITY_TITLES } from 'logic/permissions/Capability';
import {
  GranteeInfo,
  GranteeListItemContainer,
  GranteeListItemTitle,
  StyledGranteeIcon,
  StyledGranteeList,
} from 'components/permissions/CommonStyledComponents';

import useEntityGrantees from './useEntityGrantees';
import { sortGranteeShares } from './shareCounts';

const GranteeList = styled(StyledGranteeList)`
  padding: 0;
`;

type Props = {
  grn: string;
  entityTypeTitle: string;
};

const SharedWithOthersSection = ({ grn, entityTypeTitle }: Props) => {
  const { data, isInitialLoading, isError } = useEntityGrantees(grn);

  if (isInitialLoading) {
    return <Spinner />;
  }

  if (isError) {
    return <p>Could not load sharing information.</p>;
  }

  if (!data?.length) {
    return <p>This {entityTypeTitle} is not shared with others.</p>;
  }

  return (
    <GranteeList as="ul">
      {sortGranteeShares(data).map(({ grantee, capability }) => (
        <GranteeListItemContainer key={grantee.id} $currentState={null}>
          <GranteeInfo title={grantee.title}>
            <StyledGranteeIcon type={grantee.type} />
            <GranteeListItemTitle>{grantee.title}</GranteeListItemTitle>
          </GranteeInfo>
          <GranteeInfo>{CAPABILITY_TITLES[capability]}</GranteeInfo>
        </GranteeListItemContainer>
      ))}
    </GranteeList>
  );
};

export default SharedWithOthersSection;
