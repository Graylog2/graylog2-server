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
/* eslint-disable no-undef */
// The Bootstrap styles go to the top of `<head>`, so all other styles override them.
function insertAtTop(element) {
  const parent = document.querySelector('head');
  // @ts-ignore
  const lastInsertedElement = window._lastElementInsertedByStyleLoader;

  if (!lastInsertedElement) {
    parent.insertBefore(element, parent.firstChild);
  } else if (lastInsertedElement.nextSibling) {
    parent.insertBefore(element, lastInsertedElement.nextSibling);
  } else {
    parent.appendChild(element);
  }

  // @ts-ignore
  window._lastElementInsertedByStyleLoader = element;
}

const BOOTSTRAP_CSS = /src[\\/]theme[\\/]bootstrap[\\/][^\\/]+\.css$/;

const bootstrapCssRule = {
  test: BOOTSTRAP_CSS,
  use: [{ loader: 'style-loader', options: { insert: insertAtTop } }, 'css-loader'],
};

module.exports = { BOOTSTRAP_CSS, bootstrapCssRule };
