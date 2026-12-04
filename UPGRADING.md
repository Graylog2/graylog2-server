Upgrading to Graylog 7.1.x
==========================

## User Session Termination

All user sessions will be terminated when upgrading because the internal storage format for sessions has been changed.
Users will have to log in again.

## Teams Notification V2: Timezone Handling Change

Previously, timestamps in Teams Notification V2 were always displayed in UTC regardless of the configured time zone.
The **Time Zone** configuration field has been removed and the timestamp is now displayed in the viewer's local timezone
using Microsoft Teams' native Adaptive Card `DATE()` and `TIME()` functions.
For example, a timestamp will render as: **Thu, Mar 19, 2026 at 10:33 AM** (adjusted to the viewer's local timezone automatically).

A migration automatically updates notifications that use the default adaptive card template. If you use a custom
template, you will need to manually update it to use the `DATE()`/`TIME()` functions for timestamp fields.
For example: `{{DATE(${event.timestamp_processing},SHORT)}} at {{TIME(${event.timestamp_processing})}}`.
See the [Adaptive Card documentation](https://adaptivecards.io/explorer/TextBlock.html) for details on date/time formatting.

## Breaking Changes

### Graylog API Description and API Browser

The API description has been updated to use the OpenAPI 3.1 format. The built-in API browser has been modernized and
is accessible from the help menu (the `?` icon on the right side of the top navigation bar).

**The per-node API browser is no longer available and has been removed from the node details page.**

### Plugins: Removal of Perspective Plugin API

This release includes frontend plugin API changes related to perspectives.

- The `perspectives` plugin export has been removed from core.
- Plugin-provided `navigation` and `pageNavigation` entities no longer support the `perspective` key.

### Security Events UI Routes Consolidated into Alerts

The dedicated Security Events UI routes under `/security/security-events/*` have been removed in favor of the
existing Alerts routes.

If you have bookmarks, links, or runbooks pointing to old routes, update them as follows:

| Old route                                               | New route                             |
| ------------------------------------------------------- | ------------------------------------- |
| `/security/security-events/alerts`                      | `/alerts`                             |
| `/security/security-events/definitions`                 | `/alerts/definitions`                 |
| `/security/security-events/notifications`               | `/alerts/notifications`               |
| `/security/security-events/event-procedures/procedures` | `/alerts/event-procedures/procedures` |
| `/security/security-events/event-procedures/steps`      | `/alerts/event-procedures/steps`      |
| `/security/security-events/event-procedure-action`      | `/alerts/event-procedure-action`      |

### External Authentication Services: Changed Default User Time Zone

The authentication backends for Active Directory, LDAP, OIDC, Okta, and SAML previously set the time zone for
newly synchronized users to the value of the `root_timezone` config file setting. ("UTC" by default)

Graylog 7.1 introduces a configurable "default user time zone" setting for all authentication backends.
The default value is unset, meaning that the browser's time zone will be used by default.

### Formatting Change of `aggregation_conditions` Field in Aggregation Events

The `aggregation_conditions` map previously used keys with parentheses on the aggregation type. These needed to be
escaped if they were used directly in Notification templates, e.g. `${aggregation_conditions.count\\(\\)}`,
`${aggregation_conditions.sum\\(fieldname\\)}`. To avoid the need for escaping, their format has been modified to use
underscores instead, e.g. `${aggregation_conditions.count}`, `${aggregation_conditions.sum_fieldname}`. Any
existing notifications using the escaping of parentheses in explicit `aggregation_conditions` key names will need to
be modified to instead use the underscore format.

### OpenSearch-Based Anomaly Detection Removed

Anomaly detection now runs natively within Graylog, removing the dependency on OpenSearch's Anomaly Detection plugin. 
This provides a more integrated experience with Alerts and Events, and does not require OpenSearch-specific
configuration.

As part of this change, existing OpenSearch-based anomaly detectors are no longer supported and will be
automatically disabled during the upgrade to Graylog 7.1. A software migration will stop and remove all
OpenSearch anomaly detectors and delete their associated event definitions.

After the upgrade, previously configured detectors will remain visible in the Anomaly Detection Configuration page 
for reference, showing their name and whether they were previously enabled. However, the full detector
configuration (indices, feature fields, intervals, etc.) will not be displayed and detectors can no longer be
edited or re-enabled. **Note: If you have custom anomaly detectors, you should note down their configuration 
before upgrading.**

### AWS Kinesis/CloudWatch Input: Additional IAM Permissions Required

Graylog 7.1 upgrades the bundled Kinesis Client Library (KCL) that the AWS Kinesis/CloudWatch input uses, from version
2.x to 3.x. KCL 3.x changes how it coordinates work across consumers and requires additional DynamoDB IAM permissions
that were not needed by KCL 2.x.

As a result, existing AWS Kinesis/CloudWatch inputs may fail to run successfully after the upgrade until the IAM
role/policy used by the input is updated to grant the additional permissions. Review and update the policy attached to
the role Graylog uses for the input before or immediately after upgrading.

For more information, see the AWS [KCL 2.x to 3.x migration guide](https://docs.aws.amazon.com/streams/latest/dev/kcl-migration-from-2-3.html).
For the full list of IAM permissions required by KCL 3.x, see [IAM permissions for KCL 3.x](https://docs.aws.amazon.com/streams/latest/dev/kcl-migration-from-2-3.html#kcl-migration-from-2-3-IAM-permissions).

#### Required DynamoDB Permissions

**This applies to every Kinesis/CloudWatch input, whether it is new or existed before 7.1**, so a policy written for
an earlier Graylog release can look correct and still deny the input. A policy that grants only the actions KCL 2.x
needed leaves the input logging an authorization error on a fixed schedule while consuming no records. Graylog now
watches the two calls the consumer cannot work without, DynamoDB lease discovery (`Query`) and the Kinesis record
fetch (`GetRecords`), and fails the input naming the denied action once one has been denied continuously for two
minutes; a denial KCL works around, such as one affecting only lease rebalancing, still leaves the input running.

In addition to the actions the lease table already needed (`CreateTable`, `DescribeTable`, `GetItem`, `PutItem`,
`Scan`, `UpdateItem`, `DeleteItem`), KCL 3.x requires:

- **`dynamodb:Query` on `arn:aws:dynamodb:<region>:<account>:table/graylog-aws-plugin-*/index/*`.** KCL 3.x discovers
  leases through a global secondary index on the lease table. An index is a separate IAM resource from its table, so
  granting `Query` on the table alone still denies this call.
- **`dynamodb:UpdateTable` on `arn:aws:dynamodb:<region>:<account>:table/graylog-aws-plugin-*`.** KCL creates that
  index on first start. If this is denied, KCL retries the call throughout startup and then aborts, so the input fails
  with a generic initialization error rather than starting. That is outside the steady-state detection described above,
  which watches denials of `Query` and `GetRecords` on a running input, but the input still fails visibly instead of
  consuming nothing.

KCL 3.x also adds two tables per input, `<application-name>-CoordinatorState` and `<application-name>-WorkerMetricStats`,
which need the same item-level actions as the lease table (`GetItem`, `PutItem`, `UpdateItem`, `DeleteItem`, `Scan`) in
addition to `DescribeTable`: KCL holds its leader lock in `-CoordinatorState` and writes worker metrics to
`-WorkerMetricStats` every 30 seconds. KCL checks whether both tables exist on every start and treats anything other
than "table not found" as a failure, so a policy scoped to the lease table alone prevents the input from starting.

A policy whose resource is `arn:aws:dynamodb:<region>:<account>:table/graylog-aws-plugin-*` covers the lease table and
both additional tables, because their names share that prefix.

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
