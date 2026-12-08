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
import cloneDeep from 'lodash/cloneDeep';
import type { FieldValueProvider } from 'graylog-web-plugin/plugin';

import { ExternalLink, FormField } from 'components/common';
import { Checkbox, Col, FormGroup, HelpBlock, Row } from 'components/bootstrap';
import * as FormsUtils from 'util/FormsUtils';

import TemplateFieldValueProviderPreview from './TemplateFieldValueProviderPreview';

type TemplateFieldValueProviderFormProps = React.ComponentProps<FieldValueProvider['formComponent']>;

class TemplateFieldValueProviderForm extends React.Component<
  TemplateFieldValueProviderFormProps,
  {
    [key: string]: any;
  }
> {
  static type = 'template-v1';

  static defaultConfig = {
    template: '',
    exclude_empty_fields: true,
  };

  static requiredFields = ['template'];

  handleChange = (event) => {
    const { config, onChange } = this.props;
    const { name } = event.target;
    const value = FormsUtils.getValueFromInput(event.target);
    const nextProviders = cloneDeep(config.providers);
    const templateProvider = nextProviders.find((provider) => provider.type === TemplateFieldValueProviderForm.type);

    templateProvider[name] = value;

    // Requiring all values turns an unset variable into an error, so an empty value cannot occur.
    if (name === 'require_values' && value) {
      templateProvider.exclude_empty_fields = true;
    }

    onChange({ ...config, providers: nextProviders });
  };

  render() {
    const { config, validation } = this.props;
    const provider = config.providers.find((p) => p.type === TemplateFieldValueProviderForm.type);

    const helpText = (
      <span>
        Type a literal text to set to this Field or use{' '}
        <ExternalLink href="https://cdn.rawgit.com/DJCordhose/jmte/master/doc/index.html">JMTE syntax</ExternalLink> to
        add a dynamic Value.
      </span>
    );

    return (
      <Row className="row-sm">
        <Col md={7} lg={6}>
          <FormField
            id="template-provider-template"
            name="template"
            type="text"
            label="Template"
            onChange={this.handleChange}
            value={provider.template || ''}
            bsStyle={validation.errors.template ? 'error' : null}
            help={validation.errors.template || helpText}
          />

          <FormGroup>
            <Checkbox
              id="lookup-message-require-values"
              name="require_values"
              checked={provider.require_values}
              onChange={this.handleChange}>
              Require all template values to be set
            </Checkbox>
            <HelpBlock>Check this option to validate that all variables used in the Template have values.</HelpBlock>
          </FormGroup>

          <FormGroup>
            <Checkbox
              id="template-provider-exclude-empty-fields"
              name="exclude_empty_fields"
              disabled={provider.require_values}
              checked={provider.exclude_empty_fields ?? true}
              onChange={this.handleChange}>
              Exclude empty fields
            </Checkbox>
            <HelpBlock>
              Check this option to leave the Field off the Event entirely when the Template renders an empty value. When
              unchecked, the Field is added to the Event with an empty value. Always on when all Template values are
              required.
            </HelpBlock>
          </FormGroup>
        </Col>
        <Col md={5} lgOffset={1}>
          <TemplateFieldValueProviderPreview />
        </Col>
      </Row>
    );
  }
}

export default TemplateFieldValueProviderForm;
