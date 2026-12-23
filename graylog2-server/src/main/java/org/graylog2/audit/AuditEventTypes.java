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
package org.graylog2.audit;

import com.google.common.collect.ImmutableSet;

import java.util.Set;

public class AuditEventTypes implements PluginAuditEventTypes {
    public static final String NAMESPACE = "server";
    private static final String PREFIX = NAMESPACE + ":";

    public static final String ALARM_CALLBACK_CREATE = PREFIX + "alarm_callback:create";
    public static final String ALARM_CALLBACK_DELETE = PREFIX + "alarm_callback:delete";
    public static final String ALARM_CALLBACK_UPDATE = PREFIX + "alarm_callback:update";
    public static final String ALERT_CONDITION_CREATE = PREFIX + "alert_condition:create";
    public static final String ALERT_CONDITION_DELETE = PREFIX + "alert_condition:delete";
    public static final String ALERT_CONDITION_UPDATE = PREFIX + "alert_condition:update";
    public static final String ALERT_RECEIVER_CREATE = PREFIX + "alert_receiver:create";
    public static final String ALERT_RECEIVER_DELETE = PREFIX + "alert_receiver:delete";
    public static final String ALERT_RECEIVER_UPDATE = PREFIX + "alert_receiver:update";
    public static final String AUTHENTICATION_HTTP_HEADER_CONFIG_UPDATE = PREFIX + "authentication_http_header_config:update";
    public static final String AUTHENTICATION_PROVIDER_CONFIGURATION_UPDATE = PREFIX + "authentication_provider_configuration:update";
    public static final String CLUSTER_CONFIGURATION_CREATE = PREFIX + "cluster_configuration:create";
    public static final String CLUSTER_CONFIGURATION_DELETE = PREFIX + "cluster_configuration:delete";
    public static final String CLUSTER_CONFIGURATION_UPDATE = PREFIX + "cluster_configuration:update";
    public static final String MANAGED_CONFIGURATION_UPDATE = PREFIX + "managed_configuration:update";
    public static final String CERTIFICATE_RENEWAL_MANUALLY_INITIATED = PREFIX + "certificate_renewal:manual";
    public static final String CONTENT_PACK_CREATE = PREFIX + "content_pack:create";
    public static final String CONTENT_PACK_DELETE = PREFIX + "content_pack:delete";
    public static final String CONTENT_PACK_DELETE_REV = PREFIX + "content_pack:delete_rev";
    public static final String CONTENT_PACK_INSTALL = PREFIX + "content_pack:install";
    public static final String CONTENT_PACK_UNINSTALL = PREFIX + "content_pack:uninstall";
    public static final String CONTENT_PACK_ENTITY_CREATE = PREFIX + "content_pack_entity:create";
    public static final String CONTENT_PACK_ENTITY_DELETE = PREFIX + "content_pack_entity:delete";
    public static final String DASHBOARD_CREATE = PREFIX + "dashboard:create";
    public static final String DASHBOARD_DELETE = PREFIX + "dashboard:delete";
    public static final String DASHBOARD_UPDATE = PREFIX + "dashboard:update";
    public static final String DASHBOARD_WIDGET_CREATE = PREFIX + "dashboard_widget:create";
    public static final String DASHBOARD_WIDGET_DELETE = PREFIX + "dashboard_widget:delete";
    public static final String DASHBOARD_WIDGET_POSITIONS_UPDATE = PREFIX + "dashboard_widget_positions:update";
    public static final String DASHBOARD_WIDGET_UPDATE = PREFIX + "dashboard_widget:update";
    public static final String DATANODE_API_REQUEST = PREFIX + "data_node:api_request";
    public static final String DATANODE_REMOVE = PREFIX + "data_node:remove";
    public static final String DATANODE_RESET = PREFIX + "data_node:reset";
    public static final String DATANODE_STOP = PREFIX + "data_node:stop";
    public static final String DATANODE_START = PREFIX + "data_node:start";
    public static final String DATANODE_START_REPLICATION = PREFIX + "data_node:start_replication";
    public static final String DATANODE_STOP_REPLICATION = PREFIX + "data_node:stop_replication";
    public static final String DATANODE_TRIGGER_RESTART = PREFIX + "data_node:trigger_restart";
    public static final String DATANODE_ABORT_RESTART = PREFIX + "data_node:abort_restart";
    public static final String DATANODE_RESUME_RESTART = PREFIX + "data_node:resume_restart";
    public static final String ES_INDEX_CLOSE = PREFIX + "es_index:close";
    public static final String ES_INDEX_CREATE = PREFIX + "es_index:create";
    public static final String ES_INDEX_DELETE = PREFIX + "es_index:delete";
    public static final String ES_INDEX_OPEN = PREFIX + "es_index:open";
    public static final String ES_INDEX_REINDEX = PREFIX + "es_index:reindex";
    public static final String ES_INDEX_RANGE_CREATE = PREFIX + "es_index_range:create";
    public static final String ES_INDEX_RANGE_DELETE = PREFIX + "es_index_range:delete";
    public static final String ES_INDEX_RANGE_UPDATE_JOB = PREFIX + "es_index_range_update_job:start";
    public static final String ES_INDEX_RETENTION_CLOSE = PREFIX + "es_index_retention:close";
    public static final String ES_INDEX_RETENTION_DELETE = PREFIX + "es_index_retention:delete";
    public static final String ES_INDEX_RETENTION_STRATEGY_UPDATE = PREFIX + "es_index_retention_strategy:update";
    public static final String ES_INDEX_ROTATION_COMPLETE = PREFIX + "es_index_rotation:complete";
    public static final String ES_INDEX_ROTATION_STRATEGY_UPDATE = PREFIX + "es_index_rotation_strategy:update";
    public static final String ES_INDEX_TEMPLATE_UPDATE = PREFIX + "es_index_template:update";
    public static final String ES_WRITE_INDEX_UPDATE = PREFIX + "es_write_index:update";
    public static final String ES_WRITE_INDEX_UPDATE_JOB_START = PREFIX + "es_write_index_update_job:start";
    public static final String EXTRACTOR_CREATE = PREFIX + "extractor:create";
    public static final String EXTRACTOR_DELETE = PREFIX + "extractor:delete";
    public static final String EXTRACTOR_ORDER_UPDATE = PREFIX + "extractor_order:update";
    public static final String FAVORITE_FIELDS_UPDATE = PREFIX + "favorite_fields:update";
    public static final String FIELD_TYPE_MAPPING_CREATE = PREFIX + "field_type_mapping:create";
    public static final String FIELD_TYPE_MAPPING_DELETE = PREFIX + "field_type_mapping:delete";
    public static final String FIELD_TYPE_POLLING_TRIGGERED = PREFIX + "field_type_polling:trigger";

    public static final String INDEX_FIELD_TYPE_PROFILE_CREATE = PREFIX + "index_field_type_profile:create";
    public static final String INDEX_FIELD_TYPE_PROFILE_UPDATE = PREFIX + "index_field_type_profile:update";
    public static final String INDEX_FIELD_TYPE_PROFILE_DELETE = PREFIX + "index_field_type_profile:delete";
    public static final String EXTRACTOR_UPDATE = PREFIX + "extractor:update";
    public static final String GETTING_STARTED_GUIDE_OPT_OUT_CREATE = PREFIX + "getting_started_guide_opt_out:create";
    public static final String GRANTS_UPDATE = PREFIX + "grants:update";
    public static final String GROK_PATTERN_CREATE = PREFIX + "grok_pattern:create";
    public static final String GROK_PATTERN_DELETE = PREFIX + "grok_pattern:delete";
    public static final String GROK_PATTERN_IMPORT_CREATE = PREFIX + "grok_pattern_import:create";
    public static final String GROK_PATTERN_UPDATE = PREFIX + "grok_pattern:update";
    public static final String INDEX_SET_CREATE = PREFIX + "index_set:create";
    public static final String INDEX_SET_DELETE = PREFIX + "index_set:delete";
    public static final String INDEX_SET_UPDATE = PREFIX + "index_set:update";
    public static final String INDEX_SET_DELETE_FAILED_SNAPSHOT = PREFIX + "index_set:delete_failed_snapshot";
    public static final String INDEX_SET_TEMPLATE_CREATE = PREFIX + "index_set_template:create";
    public static final String INDEX_SET_TEMPLATE_DELETE = PREFIX + "index_set_template:delete";
    public static final String INDEX_SET_TEMPLATE_UPDATE = PREFIX + "index_set_template:update";
    public static final String INDEX_SET_DEFAULT_TEMPLATE_UPDATE = PREFIX + "index_set_default_template:update";
    public static final String LOAD_BALANCER_STATUS_UPDATE = PREFIX + "load_balancer_status:update";
    public static final String LOG_LEVEL_UPDATE = PREFIX + "log_level:update";
    public static final String LOOKUP_ADAPTER_CREATE = PREFIX + "lut_adapter:create";
    public static final String LOOKUP_ADAPTER_DELETE = PREFIX + "lut_adapter:delete";
    public static final String LOOKUP_ADAPTER_UPDATE = PREFIX + "lut_adapter:update";
    public static final String LOOKUP_CACHE_CREATE = PREFIX + "lut_cache:create";
    public static final String LOOKUP_CACHE_DELETE = PREFIX + "lut_cache:delete";
    public static final String LOOKUP_CACHE_UPDATE = PREFIX + "lut_cache:update";
    public static final String LOOKUP_TABLE_CREATE = PREFIX + "lut_table:create";
    public static final String LOOKUP_TABLE_DELETE = PREFIX + "lut_table:delete";
    public static final String LOOKUP_TABLE_UPDATE = PREFIX + "lut_table:update";
    public static final String MESSAGE_DECORATOR_CREATE = PREFIX + "message_decorator:create";
    public static final String MESSAGE_DECORATOR_DELETE = PREFIX + "message_decorator:delete";
    public static final String MESSAGE_DECORATOR_UPDATE = PREFIX + "message_decorator:update";
    public static final String MESSAGE_DECORATOR_VALIDATE = PREFIX + "message_decorator:validate";
    public static final String MESSAGE_INPUT_CREATE = PREFIX + "message_input:create";
    public static final String MESSAGE_INPUT_DELETE = PREFIX + "message_input:delete";
    public static final String MESSAGE_INPUT_START = PREFIX + "message_input:start";
    public static final String MESSAGE_INPUT_STOP = PREFIX + "message_input:stop";
    public static final String MESSAGE_INPUT_SETUP = PREFIX + "message_input:setup";
    public static final String MESSAGE_INPUT_UPDATE = PREFIX + "message_input:update";
    public static final String MESSAGE_OUTPUT_CREATE = PREFIX + "message_output:create";
    public static final String MESSAGE_OUTPUT_DELETE = PREFIX + "message_output:delete";
    public static final String MESSAGE_OUTPUT_START = PREFIX + "message_output:start";
    public static final String MESSAGE_OUTPUT_STOP = PREFIX + "message_output:stop";
    public static final String MESSAGE_OUTPUT_UPDATE = PREFIX + "message_output:update";
    public static final String MESSAGE_PROCESSING_LOCK = PREFIX + "message_processing:lock";
    public static final String MESSAGE_PROCESSING_START = PREFIX + "message_processing:start";
    public static final String MESSAGE_PROCESSING_STOP = PREFIX + "message_processing:stop";
    public static final String MESSAGE_PROCESSING_UNLOCK = PREFIX + "message_processing:unlock";
    public static final String MESSAGE_PROCESSOR_CONFIGURATION_UPDATE = PREFIX + "message_processor_configuration:update";
    public static final String NODE_SHUTDOWN_COMPLETE = PREFIX + "node_shutdown:complete";
    public static final String NODE_SHUTDOWN_INITIATE = PREFIX + "node_shutdown:initiate";
    public static final String NODE_STARTUP_COMPLETE = PREFIX + "node_startup:complete";
    public static final String NODE_STARTUP_INITIATE = PREFIX + "node_startup:initiate";
    public static final String ROLE_AUTHZ_DELETE = PREFIX + "role_authz_membership:delete";
    public static final String ROLE_AUTHZ_UPDATE = PREFIX + "role_authz_membership:update";
    public static final String ROLE_CREATE = PREFIX + "role:create";
    public static final String ROLE_DELETE = PREFIX + "role:delete";
    public static final String ROLE_MEMBERSHIP_DELETE = PREFIX + "role_membership:delete";
    public static final String ROLE_MEMBERSHIP_UPDATE = PREFIX + "role_membership:update";
    public static final String ROLE_UPDATE = PREFIX + "role:update";
    public static final String SAVED_SEARCH_CREATE = PREFIX + "saved_search:create";
    public static final String SAVED_SEARCH_DELETE = PREFIX + "saved_search:delete";
    public static final String SAVED_SEARCH_UPDATE = PREFIX + "saved_search:update";
    public static final String SESSION_CREATE = PREFIX + "session:create";
    public static final String SESSION_DELETE = PREFIX + "session:delete";
    public static final String STATIC_FIELD_CREATE = PREFIX + "static_field:create";
    public static final String STATIC_FIELD_DELETE = PREFIX + "static_field:delete";
    public static final String STREAM_DESTINATION_FILTER_CREATE = PREFIX + "stream_destination_filter:create";
    public static final String STREAM_DESTINATION_FILTER_DELETE = PREFIX + "stream_destination_filter:delete";
    public static final String STREAM_DESTINATION_FILTER_UPDATE = PREFIX + "stream_destination_filter:update";
    public static final String STREAM_ASSIGN_INDEX_SET = PREFIX + "stream:assign_index_set";
    public static final String STREAM_CREATE = PREFIX + "stream:create";
    public static final String STREAM_DELETE = PREFIX + "stream:delete";
    public static final String STREAM_OUTPUT_ASSIGNMENT_CREATE = PREFIX + "stream_output_assignment:create";
    public static final String STREAM_OUTPUT_ASSIGNMENT_DELETE = PREFIX + "stream_output_assignment:delete";
    public static final String STREAM_RULE_CREATE = PREFIX + "stream_rule:create";
    public static final String STREAM_RULE_DELETE = PREFIX + "stream_rule:delete";
    public static final String STREAM_RULE_UPDATE = PREFIX + "stream_rule:update";
    public static final String STREAM_START = PREFIX + "stream:start";
    public static final String STREAM_STOP = PREFIX + "stream:stop";
    public static final String STREAM_UPDATE = PREFIX + "stream:update";
    public static final String SUPPORT_BUNDLE_CREATE = PREFIX + "support_bundle:create";
    public static final String SUPPORT_BUNDLE_DELETE = PREFIX + "support_bundle:delete";
    public static final String SUPPORT_BUNDLE_DOWNLOAD = PREFIX + "support_bundle:download";
    public static final String SYSTEM_JOB_START = PREFIX + "system_job:start";
    public static final String SYSTEM_JOB_STOP = PREFIX + "system_job:stop";
    public static final String MONGODB_CHANGE_PROFILING = PREFIX + "mongodb:changeprofiling";

    public static final String SYSTEM_JOB_ACKNOWLEDGE = PREFIX + "system_job:acknowledge";
    public static final String SYSTEM_NOTIFICATION_CREATE = PREFIX + "system_notification:create";
    public static final String SYSTEM_NOTIFICATION_DELETE = PREFIX + "system_notification:delete";
    public static final String URL_ALLOWLIST_UPDATE = PREFIX + "url_allowlist:update";
    public static final String USER_ACCESS_TOKEN_CREATE = PREFIX + "user_access_token:create";
    public static final String USER_ACCESS_TOKEN_DELETE = PREFIX + "user_access_token:delete";
    public static final String USER_CREATE = PREFIX + "user:create";
    public static final String USER_DELETE = PREFIX + "user:delete";
    public static final String USER_PASSWORD_UPDATE = PREFIX + "user_password:update";
    public static final String USER_PERMISSIONS_UPDATE = PREFIX + "user_permissions:update";
    public static final String USER_PERMISSIONS_DELETE = PREFIX + "user_permissions:delete";
    public static final String USER_PREFERENCES_UPDATE = PREFIX + "user_preferences:update";
    public static final String USER_UPDATE = PREFIX + "user:update";
    public static final String USER_ROLES_UPDATE = PREFIX + "user_roles:update";
    public static final String TELEMETRY_USER_SETTINGS_UPDATE = PREFIX + "telemetry_user_settings:update";
    public static final String CONTENT_STREAM_USER_SETTINGS_UPDATE = PREFIX + "content_stream_user_settings:update";

    // must be private, otherwise the sanity check test in AuditCoverageTest picks it up and fails
    private static final String MCP_PREFIX = "mcp_server" + ":";
    public static final String MCP_PROTOCOL_INITIALIZE = MCP_PREFIX + "protocol:initialize";
    public static final String MCP_RESOURCE_LIST = MCP_PREFIX + "resource:list";
    public static final String MCP_RESOURCE_READTEMPLATES = MCP_PREFIX + "resource:read_templates";
    public static final String MCP_RESOURCE_READ = MCP_PREFIX + "resource:read";
    public static final String MCP_PROMPT_LIST = MCP_PREFIX + "prompt:list";
    public static final String MCP_PROMPT_GET = MCP_PREFIX + "prompt:get";
    public static final String MCP_TOOL_LIST = MCP_PREFIX + "tool:list";
    public static final String MCP_TOOL_CALL = MCP_PREFIX + "tool:call";
    public static final String MCP_OAUTH_AUTHORIZATION_GRANT = MCP_PREFIX + "oauth_authorization:grant";
    public static final String MCP_OAUTH_AUTHORIZATION_DENY = MCP_PREFIX + "oauth_authorization:deny";
    public static final String MCP_OAUTH_AUTHORIZATION_REVOKE = MCP_PREFIX + "oauth_authorization:revoke";
    public static final String MCP_OAUTH_TOKEN_ISSUE = MCP_PREFIX + "oauth_token:issue";
    public static final String MCP_OAUTH_TOKEN_REFRESH = MCP_PREFIX + "oauth_token:refresh";
    public static final String MCP_OAUTH_TOKEN_REVOKE = MCP_PREFIX + "oauth_token:revoke";
    public static final String MCP_OAUTH_REFRESH_TOKEN_REUSE = MCP_PREFIX + "oauth_token:refresh_token_reuse";

    public static final String OPAMP_ENROLLMENT_TOKEN_CREATE = PREFIX + "collector_enrollment_token:create";
    public static final String OPAMP_ENROLLMENT_TOKEN_DELETE = PREFIX + "collector_enrollment_token:delete";
    public static final String COLLECTOR_FLEET_CREATE = PREFIX + "collector_fleet:create";
    public static final String COLLECTOR_FLEET_DELETE = PREFIX + "collector_fleet:delete";
    public static final String COLLECTOR_FLEET_UPDATE = PREFIX + "collector_fleet:update";
    public static final String COLLECTOR_INSTANCE_DELETE = PREFIX + "collector_instance:delete";
    public static final String COLLECTOR_INSTANCE_REASSIGN = PREFIX + "collector_instance:reassign";
    public static final String COLLECTOR_SOURCE_CREATE = PREFIX + "collector_source:create";
    public static final String COLLECTOR_SOURCE_DELETE = PREFIX + "collector_source:delete";
    public static final String COLLECTOR_SOURCE_UPDATE = PREFIX + "collector_source:update";
    public static final String COLLECTORS_CONFIG_UPDATE = PREFIX + "collectors_config:update";

    private static final ImmutableSet<String> EVENT_TYPES = ImmutableSet.<String>builder()
            .add(ALARM_CALLBACK_CREATE)
            .add(ALARM_CALLBACK_DELETE)
            .add(ALARM_CALLBACK_UPDATE)
            .add(ALERT_CONDITION_CREATE)
            .add(ALERT_CONDITION_DELETE)
            .add(ALERT_CONDITION_UPDATE)
            .add(ALERT_RECEIVER_CREATE)
            .add(ALERT_RECEIVER_DELETE)
            .add(ALERT_RECEIVER_UPDATE)
            .add(AUTHENTICATION_HTTP_HEADER_CONFIG_UPDATE)
            .add(AUTHENTICATION_PROVIDER_CONFIGURATION_UPDATE)
            .add(CLUSTER_CONFIGURATION_CREATE)
            .add(CLUSTER_CONFIGURATION_DELETE)
            .add(CLUSTER_CONFIGURATION_UPDATE)
            .add(MANAGED_CONFIGURATION_UPDATE)
            .add(CONTENT_PACK_CREATE)
            .add(CONTENT_PACK_DELETE)
            .add(CONTENT_PACK_DELETE_REV)
            .add(CONTENT_PACK_INSTALL)
            .add(CONTENT_PACK_UNINSTALL)
            .add(CONTENT_PACK_ENTITY_CREATE)
            .add(CONTENT_PACK_ENTITY_DELETE)
            .add(DASHBOARD_CREATE)
            .add(DASHBOARD_DELETE)
            .add(DASHBOARD_UPDATE)
            .add(DASHBOARD_WIDGET_CREATE)
            .add(DASHBOARD_WIDGET_DELETE)
            .add(DASHBOARD_WIDGET_POSITIONS_UPDATE)
            .add(DASHBOARD_WIDGET_UPDATE)
            .add(DATANODE_API_REQUEST)
            .add(DATANODE_REMOVE)
            .add(DATANODE_RESET)
            .add(DATANODE_STOP)
            .add(DATANODE_START)
            .add(DATANODE_START_REPLICATION)
            .add(DATANODE_STOP_REPLICATION)
            .add(DATANODE_TRIGGER_RESTART)
            .add(DATANODE_ABORT_RESTART)
            .add(DATANODE_RESUME_RESTART)
            .add(DATANODE_API_REQUEST)
            .add(ES_INDEX_CLOSE)
            .add(ES_INDEX_CREATE)
            .add(ES_INDEX_DELETE)
            .add(ES_INDEX_OPEN)
            .add(ES_INDEX_REINDEX)
            .add(ES_INDEX_RANGE_CREATE)
            .add(ES_INDEX_RANGE_DELETE)
            .add(ES_INDEX_RANGE_UPDATE_JOB)
            .add(ES_INDEX_RETENTION_CLOSE)
            .add(ES_INDEX_RETENTION_DELETE)
            .add(ES_INDEX_RETENTION_STRATEGY_UPDATE)
            .add(ES_INDEX_ROTATION_COMPLETE)
            .add(ES_INDEX_ROTATION_STRATEGY_UPDATE)
            .add(ES_INDEX_TEMPLATE_UPDATE)
            .add(ES_WRITE_INDEX_UPDATE)
            .add(ES_WRITE_INDEX_UPDATE_JOB_START)
            .add(EXTRACTOR_CREATE)
            .add(EXTRACTOR_DELETE)
            .add(EXTRACTOR_ORDER_UPDATE)
            .add(EXTRACTOR_UPDATE)
            .add(FAVORITE_FIELDS_UPDATE)
            .add(FIELD_TYPE_MAPPING_CREATE)
            .add(FIELD_TYPE_MAPPING_DELETE)
            .add(FIELD_TYPE_POLLING_TRIGGERED)
            .add(GETTING_STARTED_GUIDE_OPT_OUT_CREATE)
            .add(GRANTS_UPDATE)
            .add(GROK_PATTERN_CREATE)
            .add(GROK_PATTERN_DELETE)
            .add(GROK_PATTERN_IMPORT_CREATE)
            .add(GROK_PATTERN_UPDATE)
            .add(INDEX_FIELD_TYPE_PROFILE_CREATE)
            .add(INDEX_FIELD_TYPE_PROFILE_DELETE)
            .add(INDEX_FIELD_TYPE_PROFILE_UPDATE)
            .add(INDEX_SET_CREATE)
            .add(INDEX_SET_DELETE)
            .add(INDEX_SET_UPDATE)
            .add(INDEX_SET_DELETE_FAILED_SNAPSHOT)
            .add(INDEX_SET_TEMPLATE_CREATE)
            .add(INDEX_SET_TEMPLATE_DELETE)
            .add(INDEX_SET_TEMPLATE_UPDATE)
            .add(INDEX_SET_DEFAULT_TEMPLATE_UPDATE)
            .add(LOAD_BALANCER_STATUS_UPDATE)
            .add(LOG_LEVEL_UPDATE)
            .add(LOOKUP_ADAPTER_CREATE)
            .add(LOOKUP_ADAPTER_DELETE)
            .add(LOOKUP_ADAPTER_UPDATE)
            .add(LOOKUP_CACHE_CREATE)
            .add(LOOKUP_CACHE_DELETE)
            .add(LOOKUP_CACHE_UPDATE)
            .add(LOOKUP_TABLE_CREATE)
            .add(LOOKUP_TABLE_DELETE)
            .add(LOOKUP_TABLE_UPDATE)
            .add(MESSAGE_DECORATOR_CREATE)
            .add(MESSAGE_DECORATOR_DELETE)
            .add(MESSAGE_DECORATOR_UPDATE)
            .add(MESSAGE_DECORATOR_VALIDATE)
            .add(MESSAGE_INPUT_CREATE)
            .add(MESSAGE_INPUT_DELETE)
            .add(MESSAGE_INPUT_START)
            .add(MESSAGE_INPUT_STOP)
            .add(MESSAGE_INPUT_SETUP)
            .add(MESSAGE_INPUT_UPDATE)
            .add(MESSAGE_OUTPUT_CREATE)
            .add(MESSAGE_OUTPUT_DELETE)
            .add(MESSAGE_OUTPUT_START)
            .add(MESSAGE_OUTPUT_STOP)
            .add(MESSAGE_OUTPUT_UPDATE)
            .add(MESSAGE_PROCESSING_LOCK)
            .add(MESSAGE_PROCESSING_START)
            .add(MESSAGE_PROCESSING_STOP)
            .add(MESSAGE_PROCESSING_UNLOCK)
            .add(MESSAGE_PROCESSOR_CONFIGURATION_UPDATE)
            .add(NODE_SHUTDOWN_COMPLETE)
            .add(NODE_SHUTDOWN_INITIATE)
            .add(NODE_STARTUP_COMPLETE)
            .add(NODE_STARTUP_INITIATE)
            .add(ROLE_AUTHZ_DELETE)
            .add(ROLE_AUTHZ_UPDATE)
            .add(ROLE_CREATE)
            .add(ROLE_DELETE)
            .add(ROLE_MEMBERSHIP_DELETE)
            .add(ROLE_MEMBERSHIP_UPDATE)
            .add(ROLE_UPDATE)
            .add(SAVED_SEARCH_CREATE)
            .add(SAVED_SEARCH_DELETE)
            .add(SAVED_SEARCH_UPDATE)
            .add(SESSION_CREATE)
            .add(SESSION_DELETE)
            .add(STATIC_FIELD_CREATE)
            .add(STATIC_FIELD_DELETE)
            .add(STREAM_ASSIGN_INDEX_SET)
            .add(STREAM_CREATE)
            .add(STREAM_DELETE)
            .add(STREAM_OUTPUT_ASSIGNMENT_CREATE)
            .add(STREAM_OUTPUT_ASSIGNMENT_DELETE)
            .add(STREAM_DESTINATION_FILTER_CREATE)
            .add(STREAM_DESTINATION_FILTER_DELETE)
            .add(STREAM_DESTINATION_FILTER_UPDATE)
            .add(STREAM_RULE_CREATE)
            .add(STREAM_RULE_DELETE)
            .add(STREAM_RULE_UPDATE)
            .add(STREAM_START)
            .add(STREAM_STOP)
            .add(STREAM_UPDATE)
            .add(SUPPORT_BUNDLE_CREATE)
            .add(SUPPORT_BUNDLE_DELETE)
            .add(SUPPORT_BUNDLE_DOWNLOAD)
            .add(SYSTEM_JOB_START)
            .add(SYSTEM_JOB_STOP)
            .add(SYSTEM_JOB_ACKNOWLEDGE)
            .add(SYSTEM_NOTIFICATION_CREATE)
            .add(SYSTEM_NOTIFICATION_DELETE)
            .add(URL_ALLOWLIST_UPDATE)
            .add(USER_ACCESS_TOKEN_CREATE)
            .add(USER_ACCESS_TOKEN_DELETE)
            .add(USER_CREATE)
            .add(USER_DELETE)
            .add(USER_PASSWORD_UPDATE)
            .add(USER_PERMISSIONS_UPDATE)
            .add(USER_PERMISSIONS_DELETE)
            .add(USER_PREFERENCES_UPDATE)
            .add(USER_UPDATE)
            .add(USER_ROLES_UPDATE)
            .add(TELEMETRY_USER_SETTINGS_UPDATE)
            .add(CONTENT_STREAM_USER_SETTINGS_UPDATE)
            .add(CERTIFICATE_RENEWAL_MANUALLY_INITIATED)
            .add(MCP_PROTOCOL_INITIALIZE)
            .add(MCP_RESOURCE_LIST)
            .add(MCP_RESOURCE_READ)
            .add(MCP_RESOURCE_READTEMPLATES)
            .add(MCP_TOOL_LIST)
            .add(MCP_TOOL_CALL)
            .add(MCP_PROMPT_LIST)
            .add(MCP_PROMPT_GET)
            .add(MCP_OAUTH_AUTHORIZATION_GRANT)
            .add(MCP_OAUTH_AUTHORIZATION_DENY)
            .add(MCP_OAUTH_AUTHORIZATION_REVOKE)
            .add(MCP_OAUTH_TOKEN_ISSUE)
            .add(MCP_OAUTH_TOKEN_REFRESH)
            .add(MCP_OAUTH_TOKEN_REVOKE)
            .add(MCP_OAUTH_REFRESH_TOKEN_REUSE)
            .add(MONGODB_CHANGE_PROFILING)
            .add(OPAMP_ENROLLMENT_TOKEN_CREATE)
            .add(OPAMP_ENROLLMENT_TOKEN_DELETE)
            .add(COLLECTOR_FLEET_CREATE)
            .add(COLLECTOR_FLEET_DELETE)
            .add(COLLECTOR_FLEET_UPDATE)
            .add(COLLECTOR_INSTANCE_DELETE)
            .add(COLLECTOR_INSTANCE_REASSIGN)
            .add(COLLECTOR_SOURCE_CREATE)
            .add(COLLECTOR_SOURCE_DELETE)
            .add(COLLECTOR_SOURCE_UPDATE)
            .add(COLLECTORS_CONFIG_UPDATE)
            .build();

    @Override
    public Set<String> auditEventTypes() {
        return EVENT_TYPES;
    }
}
