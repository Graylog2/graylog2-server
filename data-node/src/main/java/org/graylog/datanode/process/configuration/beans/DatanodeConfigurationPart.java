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
package org.graylog.datanode.process.configuration.beans;

import com.google.auto.value.AutoValue;
import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableMap;
import jakarta.annotation.Nullable;
import org.graylog.datanode.configuration.variants.OpensearchCertificates;
import org.graylog.datanode.process.configuration.files.DatanodeConfigFile;

import java.security.KeyStore;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;

@AutoValue
public abstract class DatanodeConfigurationPart {
    public abstract List<String> nodeRoles();

    public abstract Collection<OpensearchKeystoreItem> keystoreItems();

    /**
     * Properties written to opensearch.yml. Values are serialized to YAML as they are, so a list value becomes
     * a YAML sequence. Use lists for list settings whose values may contain commas, opensearch would split
     * plain string values by comma.
     */
    public abstract ImmutableMap<String, Object> properties();

    public abstract List<String> javaOpts();

    /**
     * TODO: this is not used anywhere!
     */
    public abstract Map<String, String> systemProperties();

    public abstract boolean securityConfigured();

    @Nullable
    public abstract KeyStore trustStore();

    @Nullable
    public abstract OpensearchCertificates opensearchCertificates();

    public abstract List<String> warnings();

    public abstract List<DatanodeConfigFile> configFiles();

    public static Builder builder() {
        return new AutoValue_DatanodeConfigurationPart.Builder()
                .nodeRoles(Collections.emptyList())
                .keystoreItems(Collections.emptySet())
                .properties(Collections.emptyMap())
                .javaOpts(Collections.emptyList())
                .configFiles(Collections.emptyList())
                .securityConfigured(false)
                .trustStore(null)
                .systemProperties(Collections.emptyMap());
    }

    @AutoValue.Builder
    public abstract static class Builder {

        public abstract Builder nodeRoles(List<String> nodeRoles);

        abstract ImmutableList.Builder<String> nodeRolesBuilder();

        public final Builder addNodeRole(String role) {
            nodeRolesBuilder().add(role);
            return this;
        }

        public abstract Builder javaOpts(List<String> javaOpts);

        abstract ImmutableList.Builder<String> javaOptsBuilder();

        public final Builder javaOpt(String opt) {
            javaOptsBuilder().add(opt);
            return this;
        }

        abstract Builder configFiles(List<DatanodeConfigFile> configFiles);

        public Builder withConfigFiles(Collection<DatanodeConfigFile> configFiles) {
            configFilesBuilder().addAll(configFiles);
            return this;
        }

        abstract ImmutableList.Builder<DatanodeConfigFile> configFilesBuilder();

        public Builder withConfigFile(DatanodeConfigFile configFile) {
            configFilesBuilder().add(configFile);
            return this;
        }

        public abstract Builder keystoreItems(Collection<OpensearchKeystoreItem> keystoreItems);

        public abstract Builder properties(Map<String, ?> properties);

        public abstract Builder opensearchCertificates(OpensearchCertificates opensearchCertificates);

        @Deprecated
        public abstract Builder securityConfigured(boolean securityConfigured);

        public abstract Builder trustStore(@Nullable KeyStore truststore);


        private final ImmutableMap.Builder<String, String> systemPropertiesBuilder = ImmutableMap.builder();

        ImmutableMap.Builder<String, String> systemPropertiesBuilder() {
            return systemPropertiesBuilder;
        }

        @Deprecated
        abstract Builder systemProperties(Map<String, String> systemProperties); // not public

        abstract DatanodeConfigurationPart autoBuild(); // not public

        @Deprecated
        public Builder systemProperty(String key, String value) {
            systemPropertiesBuilder().put(key, value);
            return this;
        }

        protected abstract ImmutableList.Builder<String> warningsBuilder();

        public Builder withWarning(String warning) {
            warningsBuilder().add(warning);
            return this;
        }

        public Builder withWarnings(List<String> warnings) {
            warningsBuilder().addAll(warnings);
            return this;
        }

        public DatanodeConfigurationPart build() {
            systemProperties(systemPropertiesBuilder.buildKeepingLast());
            return autoBuild();
        }
    }
}
