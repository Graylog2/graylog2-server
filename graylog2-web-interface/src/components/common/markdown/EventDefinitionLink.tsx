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

import { OnClickLink } from 'components/common/markdown/MarkdownLink';
import SidebarEventDefinitionDetails from 'components/event-definitions/SidebarEventDefinitionDetails';
import useCanReadEventDefinition from 'components/event-definitions/hooks/useCanReadEventDefinition';

type Props = React.PropsWithChildren<{
  id: string;
}>;

// The sidebar loads the event definition, which fails for users who may not read it.
const EventDefinitionLink = ({ id, children = null }: Props) => {
  const canRead = useCanReadEventDefinition(id);

  if (!canRead) {
    return <>{children}</>;
  }

  return (
    <OnClickLink handler={({ openSidebar }) => openSidebar(SidebarEventDefinitionDetails(id))}>{children}</OnClickLink>
  );
};

export default EventDefinitionLink;
