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
import type { VisualizationType } from 'views/types';
import VegaVisualizationConfig from 'views/logic/aggregationbuilder/visualizations/VegaVisualizationConfig';

import VegaSpecField from './VegaSpecField';
import VegaVisualization from './VegaVisualization';

type VegaVisualizationConfigFormValues = {
  spec: string;
};

const vega: VisualizationType<
  typeof VegaVisualization.type,
  VegaVisualizationConfig,
  VegaVisualizationConfigFormValues
> = {
  type: VegaVisualization.type,
  displayName: 'Vega',
  component: VegaVisualization,
  config: {
    fromConfig: (config: VegaVisualizationConfig = VegaVisualizationConfig.empty()) => ({ spec: config.spec }),
    toConfig: ({ spec = '' }: VegaVisualizationConfigFormValues) => VegaVisualizationConfig.create(spec),
    createConfig: () => ({ spec: '' }),
    fields: [
      {
        name: 'spec',
        title: 'Vega Specification',
        type: 'custom',
        id: 'vega-spec',
        component: VegaSpecField,
      },
    ],
  },
};

export default vega;
