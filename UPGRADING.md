Upgrading to Graylog 7.3.x
==========================

## Breaking Changes

### `stream_aware_field_types` Is Now Enabled by Default

The `stream_aware_field_types` option now defaults to `true`. Graylog then tracks which fields are used in which streams,
so field lists and field types match the streams you are searching in. We enabled it because more and more features rely on accurate, stream-specific field types.

If your `graylog.conf` still contains `stream_aware_field_types=false` from a previous version, the option stays disabled.
If you don't configure it (e.g. Docker setups using only environment variables), it will be enabled after the upgrade.

Enabling this option can decrease performance on systems with many streams and fields. To disable it, set
`stream_aware_field_types = false` (or `GRAYLOG_STREAM_AWARE_FIELD_TYPES=false`).

### Microsoft Defender Vulnerabilities Now Counted per Affected Application

Assets imported from Microsoft Defender now store one vulnerability per CVE and affected application, instead of
one per CVE. A CVE that affects several applications on the same machine (for example, Application A and Application B) is now
counted once for each application, so the count more accurately reflects the number of vulnerable applications that
need to be patched. This is consistent with how vulnerabilities from other scanner sources, such as CrowdStrike, are
counted.

After the first Defender scanner sync following the upgrade, vulnerability counts may be higher than before in the
following locations where they are displayed:

- The Vulnerabilities column on the Assets page
- The Vulnerabilities tab in the asset details
- The `vulnerability_count_*` fields of messages in the Asset History stream

### abuse.ch Ransomware Tracker Data Adapter and Pipeline Functions Removed

The abuse.ch Ransomware Tracker service shut down in 2019, and the data adapter and pipeline functions that used it
have returned no results since. They have now been removed:

- The `abusech_ransom_lookup_domain` and `abusech_ransom_lookup_ip` pipeline functions. Pipeline rules that still call
  them can no longer be parsed and are not executed. If such a rule is part of a pipeline stage that requires all rules
  to match, the later stages of that pipeline are not executed either. Search your pipeline rules for
  `abusech_ransom_lookup_` and remove these calls before or right after the upgrade.
- The "[Deprecated] Ransomware blocklists from abuse.ch" (`abuse-ch-ransom`) lookup table data adapter. Remaining data
  adapters of this type can no longer be loaded, and the server logs the following warning for each of them on startup:
  `Unable to load data adapter <name> of type abuse-ch-ransom, missing a factory. Is a required plugin missing?`
  Delete them under *System > Lookup Tables > Data Adapters*, together with the lookup tables that use them and any
  caches that no other lookup table uses.
- The `abusech_ransom_enabled` setting of the Threat Intelligence Lookup plugin configuration. Stored or submitted
  values are ignored, and the setting is no longer returned by the cluster configuration REST API.

## Configuration File Changes

| Option | Action    | Description |
|--------|-----------|-------------|
| `tbd`  | **added** |             |

## Java API Changes

- REST resources that return an empty `Optional` now respond with `404 Not Found` instead of `204 No Content`.
  To keep the previous behavior, return a `204 No Content` response explicitly.
- `org.graylog2.plugin.database.users.User#setPermissions` is deprecated and will be removed in Graylog 8.0.
  See [Deprecation of Direct User Permissions](#deprecation-of-direct-user-permissions) for details.
- `EventProcessorSchedulerConfig#jobDefinitionConfig()` and its `create` and builder methods now use the new
  `EventProcessorJobConfig` interface instead of `JobDefinitionConfig`. `EventProcessorExecutionJob.Config` implements
  it and inherits its getters, builder setters and `FIELD_*` constants from it. Plugins that build an
  `EventProcessorSchedulerConfig` or an `EventProcessorExecutionJob.Config` must be recompiled.
- The `PageListResponse.create` overloads that take a `total` argument are deprecated and will be removed in a
  future release. They keep their behavior. Use the overloads without `total`, which take it from the pagination info.
- The MongoDB object mapper now stores `java.time.Instant` values as BSON dates instead of ISO 8601 strings.
  BSON dates have millisecond precision. This also applies to `Instant` values passed directly to MongoDB filters
  and updates. Existing documents are not migrated, and reading still accepts all formats. Fields with an explicit
  `@JsonFormat` shape or pattern keep their format, for example `@JsonFormat(shape = JsonFormat.Shape.STRING)` for
  ISO 8601 strings or `@JsonFormat(shape = JsonFormat.Shape.NUMBER)` for decimal numbers. Both keep nanosecond
  precision. Plugins that query or sort on `Instant` fields stored as strings can keep that format by adding
  `@JsonFormat(shape = JsonFormat.Shape.STRING)`. Filter and update values for such fields must then be passed as
  `Instant.toString()`.
- The following legacy alerting classes have been removed. Legacy alert conditions were replaced by event
  definitions in Graylog 3.1, and nothing in Graylog used these classes anymore. Plugins that still reference
  them must be updated.
  - `org.graylog2.alerts.Alert`
  - `org.graylog2.alerts.AlertImpl`
  - `org.graylog2.alerts.AlertConditionBindings`
  - `org.graylog2.alerts.AlertConditionFactory`
  - `org.graylog2.alerts.types.FieldContentValueAlertCondition`
  - `org.graylog2.alerts.types.FieldValueAlertCondition`
  - `org.graylog2.alerts.types.MessageCountAlertCondition`
  - `org.graylog2.alarmcallbacks.AlarmCallbackConfiguration`
  - `org.graylog2.alarmcallbacks.AlarmCallbackConfigurationImpl`
  - `org.graylog2.alarmcallbacks.AlarmCallbackFactory`
  - `org.graylog2.rest.models.alarmcallbacks.requests.CreateAlarmCallbackRequest`
  - `org.graylog2.rest.models.streams.alerts.requests.CreateConditionRequest`
- `PluginModule#addAlertCondition` and the `Graylog2Module` methods `alertConditionBinder`,
  `installAlertCondition`, and `installAlertConditionWithCustomName` have been removed.
- `org.graylog2.alerts.AbstractAlertCondition` no longer exposes `Type`, `NegativeCheckResult`,
  `getDefaultConfigurationFields()`, or the protected constants `CK_QUERY` and `CK_QUERY_DEFAULT_VALUE`.

## REST API Endpoint Changes

This release includes the following REST API changes.

| Endpoint                                  | Description                                                                    |
|-------------------------------------------|--------------------------------------------------------------------------------|
| `GET /events/{event_id}`                  | Responds with `404 Not Found` instead of `204 No Content` for a missing event. |
| `POST /users`                             | The `permissions` field is deprecated and now optional. Assign roles instead.  |
| `PUT /users/{userId}`                     | The `permissions` field is deprecated. Assign roles instead.                   |
| `PUT /users/{username}/permissions`       | Deprecated. Will be removed in Graylog 8.0.                                    |
| `DELETE /users/{username}/permissions`    | Deprecated. Will be removed in Graylog 8.0.                                    |
| `GET /collectors`                         | Health timestamps use the `Z` UTC designator instead of `+0000`.               |
| `GET /collectors/instances/{instanceUid}` | Health timestamps use the `Z` UTC designator instead of `+0000`.               |
| `GET /opamp/enrollment-tokens`            | Token timestamps use the `Z` UTC designator instead of `+0000`.                |
| `GET`, `PUT /collectors/config`           | `token_signing_key.created_at` uses the `Z` UTC designator instead of `+0000`. |
| `/datanodes/restart` (all endpoints)      | Node timestamps use the `Z` UTC designator instead of `+0000`.                 |
| Paginated list endpoints                  | Top-level `total` matches `pagination.total` instead of `0` or all entries.    |

## Deprecation of Direct User Permissions

Besides roles and shares, users can hold permissions directly. Starting with Graylog 7.3, direct user permissions are
deprecated. Support for them will be removed in Graylog 8.0.

The web interface doesn't manage direct user permissions, so this mainly affects REST API clients. Graylog logs a
warning when a request sets direct permissions or uses one of the deprecated endpoints listed above. To avoid the
warnings, omit the `permissions` field in `POST /users` and `PUT /users/{userId}`, and assign roles instead.

Plugins that call `User#setPermissions` should assign roles instead.

## AMQP Inputs: TLS Certificate Verification

Until now, AMQP inputs that use TLS did not verify the broker's certificate and hostname. They accepted any
certificate, which allows man-in-the-middle attacks. See
[CVE-2026-63336](https://github.com/advisories/GHSA-5m9f-rphj-c435).

AMQP inputs have a new "Skip TLS verification?" option. It is enabled by default, so existing inputs keep working
without changes. Graylog 8.0 will disable the option by default.

We recommend disabling the option on all AMQP inputs that use TLS. With the option disabled, an input fails to
connect if:

- the broker certificate is self-signed or issued by a CA that is not in the trust store of Graylog's JVM
- the broker certificate has expired or is not valid yet
- the broker certificate does not contain the configured "Broker hostname"

If the broker hostname is an IP address, the certificate must list it as an IP address.

The option also appears for AMQP inputs that run on a Forwarder. Forwarder versions that don't include the updated
RabbitMQ Java client ignore the option and accept any certificate.
