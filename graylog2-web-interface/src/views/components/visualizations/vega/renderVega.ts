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
import type { Config, Spec, View } from 'vega';

import type { IsAllowlisted } from './createVegaLoader';
import createVegaLoader from './createVegaLoader';

type RenderedView = Pick<View, 'finalize'>;

// Loaded on demand to keep vega out of the main bundle.
const renderVega = async (
  container: HTMLElement,
  spec: Spec,
  config: Config,
  isAllowlisted: IsAllowlisted,
  onBlocked: (url: string) => void,
): Promise<RenderedView> => {
  const { loader, parse, View: VegaView } = await import('vega');
  const view = new VegaView(parse(spec, config), {
    container,
    renderer: 'svg',
    hover: true,
    loader: createVegaLoader(loader(), isAllowlisted, onBlocked),
  });

  await view.runAsync();

  return view;
};

export default renderVega;
