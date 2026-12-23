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
import * as Immutable from 'immutable';

import type GlobalOverride from './GlobalOverride';

import ParameterBinding from '../parameters/ParameterBinding';

export type ParameterBindings = Immutable.Map<string, ParameterBinding>;

type InternalState = {
  parameterBindings: ParameterBindings;
  globalOverride: GlobalOverride | undefined | null;
  timezone: string | undefined;
};

type JsonRepresentation = {
  global_override: GlobalOverride | undefined | null;
  parameter_bindings: ParameterBindings;
  timezone?: string;
};

export default class SearchExecutionState {
  private _value: InternalState;

  constructor(
    parameterBindings: ParameterBindings = Immutable.Map(),
    globalOverride?: GlobalOverride,
    timezone?: string,
  ) {
    this._value = { parameterBindings, globalOverride, timezone };
  }

  get parameterBindings(): ParameterBindings {
    return this._value.parameterBindings;
  }

  get globalOverride(): GlobalOverride | undefined | null {
    return this._value.globalOverride;
  }

  get timezone(): string | undefined {
    return this._value.timezone;
  }

  toBuilder(): Builder {
    const { globalOverride, parameterBindings, timezone } = this._value;

    // eslint-disable-next-line @typescript-eslint/no-use-before-define
    return new Builder(Immutable.Map({ globalOverride, parameterBindings, timezone }));
  }

  static create(
    parameterBindings: ParameterBindings,
    globalOverride?: GlobalOverride,
    timezone?: string,
  ): SearchExecutionState {
    return new SearchExecutionState(parameterBindings, globalOverride, timezone);
  }

  static empty(): SearchExecutionState {
    return new SearchExecutionState();
  }

  toJSON(): JsonRepresentation {
    const { globalOverride, parameterBindings, timezone } = this._value;

    return {
      global_override: globalOverride,
      parameter_bindings: parameterBindings,
      timezone,
    };
  }

  static fromJSON(value: JsonRepresentation): SearchExecutionState {
    const { global_override, parameter_bindings, timezone } = value;

    return SearchExecutionState.create(parameter_bindings, global_override, timezone);
  }
}

type InternalBuilderState = Immutable.Map<string, any>;

class Builder {
  value: InternalBuilderState;

  constructor(value: InternalBuilderState = Immutable.Map()) {
    this.value = value;
  }

  parameterBindings(newBindings: ParameterBindings): Builder {
    return new Builder(this.value.set('parameterBindings', newBindings));
  }

  globalOverride(globalOverride: GlobalOverride): Builder {
    return new Builder(this.value.set('globalOverride', globalOverride));
  }

  timezone(timezone: string): Builder {
    return new Builder(this.value.set('timezone', timezone));
  }

  build(): SearchExecutionState {
    const { globalOverride, parameterBindings, timezone } = this.value.toObject();

    return new SearchExecutionState(parameterBindings, globalOverride, timezone);
  }
}

const getParameterBindingValue = (executionState: SearchExecutionState, parameterName: string) =>
  executionState.parameterBindings.get(parameterName, ParameterBinding.empty()).value;

const getParameterBindingsAsMap = (bindings: ParameterBindings) =>
  bindings.flatMap<string, string>((binding: ParameterBinding, name: string) =>
    Immutable.Map({ [name]: binding.value }),
  );

export { getParameterBindingsAsMap, getParameterBindingValue };
