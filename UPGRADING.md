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

### Metrics Without Values No Longer Match Event Definition Conditions

Metrics now return the same result on all search backends if there are no values to calculate them from, for example
because no message contains the field. `avg`, `min`, `max`, `stddev`, `variance` and `percentile` have no value in this
case, and neither has `percentage` if its total is `0`. `sumofsquares` is `0`. Before, the result could be `0`, infinite
or missing, depending on the search backend.

This can change when existing event definitions trigger, because a comparison with a missing value does not match. The
following conditions could match without any value before, and no longer do:

| Search backend                | Condition examples                       | Previous value |
|-------------------------------|------------------------------------------|----------------|
| OpenSearch 3                  | `avg(x) < 5`                             | `0`            |
| OpenSearch 2, Elasticsearch 7 | `avg(x) > 5`, `min(x) > 5`, `max(x) < 5` | infinite       |
| OpenSearch 2, Elasticsearch 7 | `stddev(x) < 5`, `variance(x) < 5`       | `0`            |

Review event definitions which should also trigger if a field is missing. Add an explicit condition on the number of
values to them, for example `avg(x) < 5 OR count(x) < 1`. This works the same on all search backends.

A negated comparison does match if the value is missing, for example `NOT (avg(x) > 100)`. Use `avg(x) <= 100` instead if
it should not match in this case. This only affects event definitions which were not created in the web interface, because
it does not offer negated conditions.

See [#28843](https://github.com/Graylog2/graylog2-server/issues/28843) for details.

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
