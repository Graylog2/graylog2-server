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
const fs = require('fs');

const DEV_CLIENT = /node_modules\/@rspack\//;

// The dev server adds its client to every bundle. If it is part of the DLL manifest, the web interface and plugins
// use the one from the vendor bundle, which is not able to apply hot updates to them.
class ExcludeDevClientPlugin {
  constructor(manifestPath) {
    this.manifestPath = manifestPath;
  }

  apply(compiler) {
    compiler.hooks.afterEmit.tap('ExcludeDevClientPlugin', () => {
      const manifest = JSON.parse(fs.readFileSync(this.manifestPath, 'utf8'));
      const content = Object.fromEntries(Object.entries(manifest.content).filter(([name]) => !DEV_CLIENT.test(name)));

      fs.writeFileSync(this.manifestPath, JSON.stringify({ ...manifest, content }));
    });
  }
}

module.exports = ExcludeDevClientPlugin;
