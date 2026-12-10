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
import React from 'react';

import { Section } from 'components/common';

import styles from './TemplateFieldValueProviderPreview.css';

const TemplateFieldValueProviderPreview = () => (
  <Section className={styles.templatePreview} title="Available Fields in Template" titleAs="h3">
    <p>
      It is possible to enrich generated Events with dynamic values. You can access Fields from the Event context{' '}
      {/* eslint-disable-next-line no-template-curly-in-string */}
      with <code>{'${source.<fieldName>}'}</code>.
      <br />
      Available Fields in the Template depend on the condition that created the Event:
    </p>
    <ul>
      <li>
        <b>Filter:</b> All Fields in the original log message
      </li>
      <li>
        <b>Aggregation:</b> Fields set in Group By with their original names
      </li>
      <li>
        <b>Correlation:</b> All Fields in the last matched and non-negated Event
      </li>
    </ul>
  </Section>
);
export default TemplateFieldValueProviderPreview;
