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
import type { QualifiedUrl } from 'routing/Routes';

type SearchResultItemBase = {
  key?: string;
  type: string;
  title: string;
  score?: number;
  last_opened?: boolean;
  favorite?: boolean;
  // Shown below the title. The item stays in the list, but cannot be selected.
  disabledReason?: string;
};

type SearchResultItemLink = {
  link: QualifiedUrl<string>;
};

type SearchResultItemExternalLink = {
  externalLink: string;
};

type ActionArguments = {
  logout: () => void;
  showHotkeysModal: () => void;
  toggleScratchpad: () => void;
  toggleThemeMode: () => void;
};
type SearchResultItemAction = {
  action: (args: ActionArguments) => void;
};

export type SearchResultItem = SearchResultItemBase &
  (SearchResultItemLink | SearchResultItemExternalLink | SearchResultItemAction);

/**
 * Offers to do something with the text the user typed, e.g. to ask about it. Its item is shown last, whatever else
 * matches the text.
 */
export type QuickJumpQueryActionAvailability =
  | { status: 'available' }
  // Shown, but cannot be used now, e.g. while the feature behind it is not set up.
  | { status: 'disabled'; reason: string }
  | { status: 'hidden' };

export type QuickJumpQueryAction = {
  key: string;
  // Returns the item for the typed text; a hook, so the item's action can use other hooks.
  useItem: () => (query: string) => SearchResultItem;
  // Available when missing.
  useAvailability?: () => QuickJumpQueryActionAvailability;
};
