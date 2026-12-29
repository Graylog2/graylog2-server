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
package org.graylog2.plugin.configuration.fields;

import java.util.Collections;
import java.util.List;
import java.util.Map;

public abstract class AbstractConfigurationField implements ConfigurationField {
    protected final String field_type;
    protected final String name;
    protected final String humanName;
    protected final String description;
    protected final ConfigurationField.Optional optional;
    protected int position;
    protected final boolean isEncrypted;
    protected boolean isAdvanced = false;

    public AbstractConfigurationField(String field_type, String name, String humanName, String description, ConfigurationField.Optional optional) {
        this(field_type, name, humanName, description, optional, DEFAULT_POSITION, false);
    }

    public AbstractConfigurationField(String field_type, String name, String humanName, String description, ConfigurationField.Optional optional, int position) {
        this(field_type, name, humanName, description, optional, position, false);
    }

    public AbstractConfigurationField(String field_type, String name, String humanName, String description, ConfigurationField.Optional optional, int position, boolean isEncrypted) {
        this.field_type = field_type;
        this.name = name;
        this.humanName = humanName;
        this.description = description;
        this.optional = optional;
        this.position = position;
        this.isEncrypted = isEncrypted;
    }

    @Override
    public String getFieldType() {
        return field_type;
    }

    @Override
    public ConfigurationField.Optional isOptional() {
        return optional;
    }

    @Override
    public String getName() {
        return name;
    }

    @Override
    public String getHumanName() {
        return humanName;
    }

    @Override
    public String getDescription() {
        return description;
    }

    @Override
    public List<String> getAttributes() {
        return Collections.emptyList();
    }

    @Override
    public Map<String, Map<String, String>> getAdditionalInformation() {
        return Collections.emptyMap();
    }

    @Override
    public int getPosition() {
        return position;
    }

    @Override
    public boolean isEncrypted() {
        return isEncrypted;
    }

    @Override
    public boolean isAdvanced() {
        return isAdvanced;
    }

    /**
     * Marks the field as an advanced setting, see {@link ConfigurationField#isAdvanced()}.
     *
     * @return this field, to add it to a {@link org.graylog2.plugin.configuration.ConfigurationRequest} in one step
     */
    public AbstractConfigurationField setAdvanced(boolean advanced) {
        this.isAdvanced = advanced;
        return this;
    }
}
