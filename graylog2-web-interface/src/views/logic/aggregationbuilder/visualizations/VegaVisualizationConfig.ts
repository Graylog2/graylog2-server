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
import VisualizationConfig from 'views/logic/aggregationbuilder/visualizations/VisualizationConfig';

export type VegaVisualizationConfigJSON = {
  spec: string;
};

export default class VegaVisualizationConfig extends VisualizationConfig {
  private readonly _spec: string;

  constructor(spec: string) {
    super();

    this._spec = spec;
  }

  get spec() {
    return this._spec;
  }

  static create(spec: string) {
    return new VegaVisualizationConfig(spec);
  }

  static empty() {
    return new VegaVisualizationConfig('');
  }

  toJSON(): VegaVisualizationConfigJSON {
    return { spec: this._spec };
  }

  static fromJSON(_type: string, value: VegaVisualizationConfigJSON = { spec: '' }) {
    return VegaVisualizationConfig.create(value.spec ?? '');
  }
}
