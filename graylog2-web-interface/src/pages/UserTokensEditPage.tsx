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
import { useEffect, useState, useCallback } from 'react';
import { useQueryClient } from '@tanstack/react-query';

import withParams from 'routing/withParams';
import { Row, Col } from 'components/bootstrap';
import DocsHelper from 'util/DocsHelper';
import UsersDomain from 'domainActions/users/UsersDomain';
import { PageHeader, DocumentTitle, Spinner, IfPermitted } from 'components/common';
import TokenList from 'components/users/TokenList';
import UsersPageNavigation from 'components/users/navigation/UsersPageNavigation';
import UserActionLinks from 'components/users/navigation/UserActionLinks';
import useBasicUser from 'hooks/useBasicUser';
import useCurrentUser from 'hooks/useCurrentUser';
import McpClientGrants from 'components/mcp-oauth/McpClientGrants';
import { GRANTS_QUERY_KEY } from 'components/mcp-oauth/useMcpClientGrants';

type Props = {
  params: {
    userId: string;
  };
};

const PageTitle = ({ fullName }: { fullName: string | null | undefined }) => (
  <>
    Edit Tokens Of User{' '}
    {fullName && (
      <>
        - <i>{fullName}</i>
      </>
    )}
  </>
);

const _loadTokens = (loadedUser, setTokens) => {
  if (loadedUser) {
    UsersDomain.loadTokens(loadedUser.id).then(setTokens);
  }
};

const _createToken = (tokenName, userId, loadTokens, setCreatingToken, tokenTtl) => {
  const promise = UsersDomain.createToken(userId, tokenName, tokenTtl);

  setCreatingToken(true);

  return promise
    .then((token) => {
      loadTokens();

      return token;
    })
    .finally(() => {
      setCreatingToken(false);
    });
};

const UserEditPage = ({ params }: Props) => {
  const [tokens, setTokens] = useState([]);
  const [creatingToken, setCreatingToken] = useState(false);

  const userId = params?.userId;

  const { data: loadedUser } = useBasicUser(userId, { enabled: !!userId });
  const currentUser = useCurrentUser();

  const queryClient = useQueryClient();
  const loadTokens = useCallback(() => _loadTokens(loadedUser, setTokens), [loadedUser]);
  const onTokenDelete = useCallback(() => {
    loadTokens();
    queryClient.invalidateQueries({ queryKey: GRANTS_QUERY_KEY });
  }, [loadTokens, queryClient]);
  const _handleTokenCreate = ({ tokenName, tokenTtl }: { tokenName: string; tokenTtl: string }) =>
    _createToken(tokenName, userId, loadTokens, setCreatingToken, tokenTtl);

  useEffect(() => {
    loadTokens();
  }, [loadTokens, loadedUser]);

  return (
    <DocumentTitle title={`Edit Tokens Of User ${loadedUser?.fullName ?? ''}`}>
      <UsersPageNavigation />
      <PageHeader
        title={<PageTitle fullName={loadedUser?.fullName} />}
        actions={
          <UserActionLinks
            userId={userId}
            username={loadedUser?.username ?? ''}
            userIsReadOnly={loadedUser?.readOnly ?? false}
          />
        }
        documentationLink={{
          title: 'Permissions documentation',
          path: DocsHelper.PAGES.USERS_ROLES,
        }}>
        <span>You can create new tokens or delete old ones.</span>
      </PageHeader>

      <Row className="content">
        <Col lg={12}>
          {loadedUser ? (
            <>
              <TokenList
                tokens={tokens}
                user={loadedUser}
                onCreate={_handleTokenCreate}
                creatingToken={creatingToken}
                onDelete={onTokenDelete}
              />
              {loadedUser.id === currentUser?.id && (
                <IfPermitted permissions="mcp_server:access">
                  <hr />
                  <McpClientGrants onRevoke={loadTokens} />
                </IfPermitted>
              )}
            </>
          ) : (
            <Row>
              <Col xs={12}>
                <Spinner />
              </Col>
            </Row>
          )}
        </Col>
      </Row>
    </DocumentTitle>
  );
};

export default withParams(UserEditPage);
