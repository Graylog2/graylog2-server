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
/* eslint-disable @typescript-eslint/no-require-imports,no-undef */
const { spawn } = require('child_process');
const path = require('path');

const pluginName = 'TsgoCheckPlugin';

// One check at a time across all compilers, so their peak memory does not add up.
const pending = new Map();
const errorsByProject = new Map();
let running;
let devServer;
let isListeningForClients = false;

const parseErrors = (output, projectDir, reposRoot) => {
  const errors = [];

  output.split('\n').forEach((line) => {
    const fileError = line.match(/^(.+)\((\d+),(\d+)\): error (TS\d+: .*)$/);
    const globalError = line.match(/^error (TS\d+: .*)$/);

    if (fileError) {
      const [, file, row, column, message] = fileError;
      errors.push({
        moduleName: path.relative(reposRoot, path.resolve(projectDir, file)),
        loc: `${row}:${column}`,
        message,
      });
    } else if (globalError) {
      errors.push({ moduleName: path.relative(reposRoot, projectDir), message: globalError[1] });
    } else if (line.trim() && errors.length > 0) {
      errors[errors.length - 1].message += `\n${line}`;
    }
  });

  return errors;
};

// Plugin checks also report errors of the core files they import.
const allErrors = () => {
  const errors = new Map(
    [...errorsByProject.values()].flat().map((error) => [`${error.moduleName}:${error.loc}:${error.message}`, error]),
  );

  return [...errors.values()];
};

const sendErrors = (clients) => {
  const errors = allErrors();

  if (errors.length > 0) {
    devServer.sendMessage(clients, 'errors', errors);
  } else {
    // Dismisses the overlay without reloading the page, unlike `ok`.
    devServer.sendMessage(clients, 'still-ok');
  }
};

// The web socket server does not exist yet when the dev server hands itself to us.
const listenForClients = () => {
  if (isListeningForClients || !devServer?.webSocketServer) {
    return;
  }

  isListeningForClients = true;
  devServer.webSocketServer.implementation.on('connection', (client) => {
    if (!running && pending.size === 0 && allErrors().length > 0) {
      sendErrors([client]);
    }
  });
};

const report = () => {
  if (!devServer?.webSocketServer) {
    return;
  }

  listenForClients();
  sendErrors(devServer.webSocketServer.clients);
};

const runNext = () => {
  if (running || pending.size === 0) {
    return;
  }

  const [tsconfig, { tsgo, label, reposRoot }] = pending.entries().next().value;
  pending.delete(tsconfig);

  const projectDir = path.dirname(tsconfig);
  const startedAt = Date.now();
  let output = '';
  running = spawn(tsgo, ['--noEmit', '--pretty', 'false', '-p', tsconfig], { cwd: projectDir });
  running.stdout.on('data', (data) => {
    output += data;
  });
  running.on('close', () => {
    const errors = parseErrors(output, projectDir, reposRoot);
    const duration = ((Date.now() - startedAt) / 1000).toFixed(1);
    const summary = errors.length === 0 ? 'No type errors found' : `Found ${errors.length} type error(s)`;
    process.stdout.write(`${output}[tsgo ${label}] ${summary} in ${duration}s.\n`);

    errorsByProject.set(tsconfig, errors);
    running = undefined;

    if (pending.size === 0) {
      report();
    }

    runNext();
  });
};

process.once('exit', () => running?.kill());

class TsgoCheckPlugin {
  static setDevServer(server) {
    devServer = server;
  }

  constructor({ tsconfig, webInterfaceRoot, label }) {
    this.tsconfig = tsconfig;
    this.tsgo = path.resolve(webInterfaceRoot, 'node_modules/.bin/tsgo');
    this.reposRoot = path.resolve(webInterfaceRoot, '../..');
    this.label = label;
  }

  apply(compiler) {
    compiler.hooks.done.tap(pluginName, () => {
      if (!compiler.watchMode) {
        return;
      }

      pending.set(this.tsconfig, { tsgo: this.tsgo, label: this.label, reposRoot: this.reposRoot });
      runNext();
    });
  }
}

module.exports = TsgoCheckPlugin;
