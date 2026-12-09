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
type EmitArgs<P> = [P] extends [void] ? [] : [P];

export type Listener<P> = (...args: EmitArgs<P>) => void;

const createEventEmitter = <Events extends Record<string, unknown>>() => {
  const listeners: { [K in keyof Events]?: Set<Listener<Events[K]>> } = Object.create(null);

  return {
    on: <K extends keyof Events>(event: K, listener: Listener<Events[K]>) => {
      const eventListeners = listeners[event] ?? new Set<Listener<Events[K]>>();
      eventListeners.add(listener);
      listeners[event] = eventListeners;

      return () => {
        eventListeners.delete(listener);

        if (eventListeners.size === 0 && listeners[event] === eventListeners) {
          delete listeners[event];
        }
      };
    },
    emit: <K extends keyof Events>(event: K, ...args: EmitArgs<Events[K]>) => {
      [...(listeners[event] ?? [])].forEach((listener) => {
        try {
          listener(...args);
        } catch (error) {
          // eslint-disable-next-line no-console
          console.error(`Listener for '${String(event)}' failed:`, error);
        }
      });
    },
  };
};

export default createEventEmitter;
