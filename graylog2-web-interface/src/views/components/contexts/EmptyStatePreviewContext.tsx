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
import { useMemo, useState } from 'react';

import { singleton } from 'logic/singleton';

export type EmptyStatePreview = {
  // The markdown shown on top of the widget while the empty state is edited, `undefined` when it is not edited.
  text: string | undefined;
  setText: (text: string | undefined) => void;
};

// Provider and consumers must share one context instance, also when this module is evaluated more than once.
const EmptyStatePreviewContext = singleton('contexts.EmptyStatePreview', () =>
  React.createContext<EmptyStatePreview>({
    text: undefined,
    setText: () => {},
  }),
);

export const EmptyStatePreviewProvider = ({ children }: React.PropsWithChildren) => {
  const [text, setText] = useState<string | undefined>(undefined);
  const value = useMemo(() => ({ text, setText }), [text]);

  return <EmptyStatePreviewContext.Provider value={value}>{children}</EmptyStatePreviewContext.Provider>;
};

export default EmptyStatePreviewContext;
