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

## Configuration File Changes

| Option | Action    | Description |
|--------|-----------|-------------|
| `tbd`  | **added** |             |

## Java API Changes

- REST resources that return an empty `Optional` now respond with `404 Not Found` instead of `204 No Content`.
  To keep the previous behavior, return a `204 No Content` response explicitly.
- `Transport.Config` has two new default methods, `withNewInputDefaults()` and `withStoredInputDefaults()`.
  A transport can use them to add a setting whose default for new inputs differs from the value that applies to
  existing inputs without the setting. `InputServiceImpl` applies `withNewInputDefaults()` when it saves a new input
  and `withStoredInputDefaults()` when it reads an input. Reading an input doesn't change the stored input in the
  database, but saving an input that was read through `InputService` (e.g., when updating an input) persists the
  applied defaults.
- `InputService#all()`, `InputService#findForThisNode()` and `InputService#findForThisNodeOrGlobal()` now return
  encrypted configuration fields as `EncryptedValue` instead of a `Map`, like the other read methods of `InputService`.

## REST API Endpoint Changes

The following REST API changes have been made.

| Endpoint                 | Description                                                                                                                                    |
|--------------------------|------------------------------------------------------------------------------------------------------------------------------------------------|
| `GET /events/{event_id}` | Responds with `404 Not Found` instead of `204 No Content` for a missing event.                                                                 |
| `GET /system/inputs`     | Returns encrypted input configuration fields as an `is_set` flag instead of the encrypted value and salt, like `GET /system/inputs/{inputId}`. |
