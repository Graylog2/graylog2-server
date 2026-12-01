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
export type ValidationState = 'error' | 'success' | 'warning';
export type TimeUnit = 'NANOSECONDS' | 'MICROSECONDS' | 'MILLISECONDS' | 'SECONDS' | 'MINUTES' | 'HOURS' | 'DAYS';

export type MarkdownConfigType = {
  allow_all_image_sources: boolean;
  allowed_image_sources: string;
};

export type WelcomePageConfigType = {
  disable_metrics: boolean;
  /** Markdown shown by welcome page widgets without results, keyed by the title of the widget. */
  empty_states?: { [widgetTitle: string]: string };
};
