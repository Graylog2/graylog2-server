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
import createEventEmitter from './createEventEmitter';

describe('createEventEmitter', () => {
  it('calls listeners of the emitted event with its payload', () => {
    const emitter = createEventEmitter<{ report: string; other: number }>();
    const onReport = jest.fn();
    const onOther = jest.fn();
    emitter.on('report', onReport);
    emitter.on('other', onOther);

    emitter.emit('report', 'failure');

    expect(onReport).toHaveBeenCalledWith('failure');
    expect(onOther).not.toHaveBeenCalled();
  });

  it('calls listeners of events without payload', () => {
    const emitter = createEventEmitter<{ change: void }>();
    const listener = jest.fn();
    emitter.on('change', listener);

    emitter.emit('change');

    expect(listener).toHaveBeenCalledTimes(1);
  });

  it('supports dynamic keys', () => {
    const emitter = createEventEmitter<Record<string, void>>();
    const listener = jest.fn();
    emitter.on('first', listener);

    emitter.emit('second');
    emitter.emit('first');

    expect(listener).toHaveBeenCalledTimes(1);
  });

  it('stops calling a listener after it unsubscribed', () => {
    const emitter = createEventEmitter<{ change: void }>();
    const listener = jest.fn();
    const unsubscribe = emitter.on('change', listener);

    unsubscribe();
    emitter.emit('change');

    expect(listener).not.toHaveBeenCalled();
  });

  it('keeps listeners which subscribed after another one unsubscribed', () => {
    const emitter = createEventEmitter<{ change: void }>();
    const first = jest.fn();
    const second = jest.fn();
    const unsubscribeFirst = emitter.on('change', first);
    unsubscribeFirst();
    emitter.on('change', second);

    unsubscribeFirst();
    emitter.emit('change');

    expect(second).toHaveBeenCalledTimes(1);
  });

  it('calls listeners subscribed during an emit only on the next emit', () => {
    const emitter = createEventEmitter<{ change: void }>();
    const late = jest.fn();
    emitter.on('change', () => emitter.on('change', late));

    emitter.emit('change');

    expect(late).not.toHaveBeenCalled();

    emitter.emit('change');

    expect(late).toHaveBeenCalledTimes(1);
  });

  it('calls remaining listeners when a listener unsubscribes during an emit', () => {
    const emitter = createEventEmitter<{ change: void }>();
    const second = jest.fn();
    const unsubscribe = emitter.on('change', () => unsubscribe());
    emitter.on('change', second);

    emitter.emit('change');

    expect(second).toHaveBeenCalledTimes(1);
  });

  it('calls remaining listeners and logs the error when a listener throws', () => {
    const consoleError = jest.spyOn(console, 'error').mockImplementation(() => {});
    const emitter = createEventEmitter<{ change: void }>();
    const error = new Error('Boom!');
    const second = jest.fn();
    emitter.on('change', () => {
      throw error;
    });
    emitter.on('change', second);

    emitter.emit('change');

    expect(second).toHaveBeenCalledTimes(1);
    expect(consoleError).toHaveBeenCalledWith("Listener for 'change' failed:", error);

    consoleError.mockRestore();
  });
});
