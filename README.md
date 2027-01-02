# micronaut-it-alerting-service

BIAN-aligned Service Domain **it-alerting** (Control Record: `Alert`), port `8104`.

The second slice of Journey 14 (operations): when something the health monitor watches goes down, IT staff get an **incident**, once, and a
note when it is back. An `AlertRule` says what to do (which check, with what impact and urgency, for which requester); an `Alert` is one
outage of one check, opened and resolved by this service itself, never by hand.

## What it guarantees, and what it does not

- **One alert and one incident per outage** (ADR-030): a scheduler (every 5 s) reads the tenant's checks from the health monitor. A check
  seen `DOWN` with an ACTIVE rule covering it gets an alert and an incident; while it stays down nothing more is opened; when it is seen
  `UP` the alert is `RESOLVED` and the incident gets an **internal note**. The incident is **never closed automatically**.
- **The oldest ACTIVE rule that covers the check wins.** A paused rule opens nothing, but never keeps an open alert from being resolved.
- **Alert first, incident second** (ADR-030): if the incident service is down the alert stays open without an incident and the next round
  retries. Nothing is lost on a restart: the state is the alerts.
- **Safe with several instances** (ADR-033): one OPEN alert per check is a partial unique index; every change is guarded by the status
  loaded; the loser of a race does nothing (only the winner of a resolve comments on the incident).
- **Nothing leaks from upstream** (ADR-031): the target of a check is never read, and an error says which service and which HTTP status,
  never what it answered. Calls go through the public routes as the service identity `system:alerting`.
- **Staff only** (ADR-032): every route refuses a `REQUESTER` with 403 `ERR-ALR-00403`; another tenant's rule or alert answers 404.
- **A flapping check reopens its alert** (ADR-034): down again within the rule's `reopenWithinMinutes` (default 30, 0 = never) of a resolution,
  and with its incident still being worked, the same alert is reopened and the incident gets a note; a finished incident means a new alert.
- **Maintenance windows silence a check** (ADR-035): while a window covers it no alert is opened or reopened and no opened, reopened or escalation notice is sent; a
  recovery is still recorded and announced. A window is cancelled, never edited.
- **Alerts are classified from a fixed list** (ADR-040): a rule may name an `alertClass` (`AVAILABILITY`, `CAPACITY`, `PROTECTION`, `CONTRACT`; left out means the one of its source) and a `component` (`NETWORK`, `COMPUTE`, `STORAGE`, `DATABASE`, `APPLICATION`, `SECURITY`, `CLOUD`, `OTHER`; optional). An alert keeps the classification its rule had when it opened, the incident description says it, and `GET /retrieve` filters on `alertClass` and `component`. Alerts opened before this have none.
- **People are told through webhooks** (ADR-036): a rule names an environment variable (`THINKLAB_ALERT_HOOK_...`, never the address) for the
  opened, reopened and resolved notices, and a second one for an **escalation** when the incident is still `NEW` after `escalateAfterMinutes`.
  Sent once whatever the number of instances, https only, a failure is kept on the alert and never fails the evaluation.
- **People on call are called** (ADR-045): a rule may name a schedule of `it-on-call` in `onCallScheduleId`. As soon as the incident exists it goes there, once
  per cycle of the outage; who is called, by which level and until when is of that service. Tried for ten minutes when it does not answer.
- **The platform is told** (ADR-046) when an alert is opened, changes status or ends, with `THINKLAB_EVENTS_ENABLED` on: `alert.opened`, `alert.changed`, `alert.closed`, through the outbox, for the
  integration hub. Only what it is and how it stands, never a word that somebody wrote.
- **Alerting reads every registry through one contract** (ADR-044, platform ADR-001): each registry judges its own promises and answers
  `GET <registry>/promises/retrieve?changedWithinDays=&limit=` with a verdict (`BROKEN`, `KEPT`, `NOT_JUDGED`), a fixed code when broken, its status and
  when it changed; alerting only turns `BROKEN` into DOWN, `KEPT` into UP, and the code into the alert's error. A new source is an entry of
  `thinklab.alerting.registries.<SOURCE>` (the service address and the BIAN path) and a line in the source list of the domain: no client, no DTO, no mapping
  of a registry's fields. What follows describes what each source means; the judgement itself now lives in the registry.
- **Broken promises are alerted too** (ADR-037): a rule has a `source` (`HEALTH_CHECK` by default, `BACKUP`, `PATCH`, `CAPACITY`); the backup, patch and capacity
  registries are read only while an ACTIVE rule watches them, and an RPO breach (or overdue restore test), an overdue patch or a CRITICAL capacity policy is a
  DOWN thing with a fixed error code. A paused or not yet judged policy neither opens nor resolves; a registry that cannot be read is skipped for that round.
- **Agreements about to end are alerted too** (ADR-038): the source `VENDOR` watches the vendor registry's agreements; `EXPIRING` or `EXPIRED`
  is DOWN (`AGREEMENT_EXPIRING`, `AGREEMENT_EXPIRED`), `IN_FORCE` is UP (a renewal resolves the alert), not started or paused is not judged.
- **Licences over their limit are alerted too** (ADR-039): the source `LICENSE` watches the licence registry; `OVER_LIMIT` is DOWN
  (`LICENSE_OVER_LIMIT`), `OK` or `NEAR_LIMIT` is UP, no count yet or paused is not judged.
- **Recovery plans that stop being ready are alerted too** (ADR-041): the source `DR` watches the DR registry; `LAST_EXERCISE_FAILED`,
  `OBJECTIVE_MISSED` and `TEST_OVERDUE` are DOWN (`DR_EXERCISE_FAILED`, `DR_OBJECTIVE_MISSED`, `DR_TEST_OVERDUE`), `READY` is UP (a later passing
  exercise resolves the alert), never exercised yet or paused is not judged.
- **Cloud resources that go missing are alerted too** (ADR-042): the source `CLOUD_INVENTORY` watches the cloud inventory; a resource the discovery tool has
  not seen for too long (`MISSING`) is DOWN (`CLOUD_RESOURCE_MISSING`), one seen lately is UP, and one reported terminated is UP too (removed on purpose: an
  alert about it is resolved, and it never opens one). Alerts are `AVAILABILITY` by default.
- **Purchase orders that are late are alerted too** (ADR-043): the source `PROCUREMENT` watches the procurement registry; a placed order that is not completely
  received and is past its expected day is DOWN (`PURCHASE_ORDER_LATE`), a placed order that is not late is UP, and so is a cancelled one (nothing is owed: an
  alert about it is resolved, and, being cancelled, it never opens one). Alerts are `CONTRACT` by default.
- **Vulnerabilities past their deadline are alerted too** (ADR-045): the source `VULNERABILITY` watches the vulnerability registry; one that is still open after the
  day it should have been corrected is DOWN (`VULNERABILITY_PAST_DUE`), and it is UP when it is corrected or accepted. Alerts are `PROTECTION` by default.
- **No duplicate incident** (incident ADR-034): the incident is opened under the alert id as idempotency key, so a retry, a lost race or a
  crash between the incident and its link never opens a second one.
- **Not here yet:** grouping many checks into one incident, closing the
  incident when the check recovers, events instead of polling.

## BIAN Behavior Qualifier Contract

`X-Tenant-Id` is mandatory on every call; `X-Executor` is mandatory on the actions; `X-Role` is optional and, with platform security on,
comes from the verified token.

| Behavior Qualifier | Route |
|---|---|
| rule/initiate | `POST /it-alerting/v1/rule/initiate` `{"name":"Production down","source":"HEALTH_CHECK|BACKUP|PATCH|CAPACITY|VENDOR|LICENSE|DR|CLOUD_INVENTORY|PROCUREMENT|VULNERABILITY (optional)","checkId":"<uuid, optional>","impact":"HIGH","urgency":"MEDIUM","requesterId":"<uuid>","notifyTarget":"THINKLAB_ALERT_HOOK_OPS","escalateTarget":"THINKLAB_ALERT_HOOK_ONCALL","escalateAfterMinutes":15,"reopenWithinMinutes":30,"alertClass":"CAPACITY","component":"STORAGE","onCallScheduleId":"<uuid, optional>"}` (no `source` = health checks; no `checkId` = every check or policy of that source; the seven last fields are optional) |
| rule/retrieve | `GET /it-alerting/v1/rule/{id}/retrieve` |
| rule/retrieve (collection) | `GET /it-alerting/v1/rule/retrieve` (oldest first) |
| rule/update | `PUT /it-alerting/v1/rule/{id}/update` (the whole definition again, in any status) |
| rule/control/pause | `PUT /it-alerting/v1/rule/{id}/control/pause` (ACTIVE -> PAUSED) |
| rule/control/resume | `PUT /it-alerting/v1/rule/{id}/control/resume` (PAUSED -> ACTIVE) |
| rule/audit-log/retrieve | `GET /it-alerting/v1/rule/{id}/audit-log/retrieve` |
| window/initiate | `POST /it-alerting/v1/window/initiate` `{"name":"Patching","checkId":"<uuid, optional>","startsAt":"<instant>","endsAt":"<instant>"}` (no `checkId` = every check; at most 30 days; cannot end in the past) |
| window/retrieve | `GET /it-alerting/v1/window/{id}/retrieve` and `GET /it-alerting/v1/window/retrieve` (newest start first) |
| window/control/cancel | `PUT /it-alerting/v1/window/{id}/control/cancel` (ACTIVE -> CANCELLED: the silence stops at once) |
| window/audit-log/retrieve | `GET /it-alerting/v1/window/{id}/audit-log/retrieve` |
| retrieve | `GET /it-alerting/v1/{id}/retrieve` |
| retrieve (collection) | `GET /it-alerting/v1/retrieve?status=&checkId=`: comes in parts, newest first, 100 at a time and at most 500 with `limit`, the address of the next one in the `Link` header (kit ADR-018) |
| audit-log/retrieve | `GET /it-alerting/v1/{id}/audit-log/retrieve` |
| evaluation/execute | `PUT /it-alerting/v1/evaluation/execute` (looks at the tenant right now, as the scheduler does: `{"opened":1,"resolved":0,"incidentsOpened":1,"reopened":0,"notified":1}`; 503 when the monitor does not answer, 502 when it refuses) |

```text
rule:   ACTIVE <-> PAUSED
alert:  OPEN <-> RESOLVED     (OPEN may or may not have an incident yet; `problem` says why not; RESOLVED -> OPEN is a reopening)
window: ACTIVE -> CANCELLED
```

Impact and urgency are `LOW`, `MEDIUM` or `HIGH`, as the incident service takes them. The requester is the person the incident is filed
for (the incident service requires one).

```bash
curl -X PUT "http://localhost:8104/it-alerting/v1/evaluation/execute" -H "X-Tenant-Id: <organisationId>" -H "X-Executor: <userId>"
```

## Error catalog

| Code | HTTP | Meaning |
|---|---|---|
| `ERR-ALR-00403` | 403 | A REQUESTER used alerting (ADR-032) |
| `ERR-ALR-00404` | 404 | Rule, alert or maintenance window not found (another tenant's answers the same) |
| `ERR-ALR-00409` | 409 | Duplicate rule name, illegal transition (pause a paused rule), or it changed while the write was applied (retry) |
| `ERR-ALR-00502` | 502 | The health monitor refused to be read (ADR-031) |
| `ERR-DEPENDENCY-00503` | 503 | The health monitor, the Hash Token Registry or the database is not answering; try again (`Retry-After`) |
| `ERR-VALIDATION-00400` | 400 | Payload/header/identifier validation failure |
| `ERR-INTERNAL-00500` | 500 | Unexpected technical failure |

## Configuration

`HEALTH_MONITORING_SERVICE_URL` (default `http://localhost:8103`), `INCIDENT_SERVICE_URL` (default `http://localhost:8098`), `BACKUP_REGISTRY_SERVICE_URL` (8105), `PATCH_REGISTRY_SERVICE_URL` (8106), `CAPACITY_REGISTRY_SERVICE_URL` (8107), `VENDOR_REGISTRY_SERVICE_URL` (8108), `LICENSE_REGISTRY_SERVICE_URL` (8109), `DR_REGISTRY_SERVICE_URL` (8112), `CLOUD_INVENTORY_SERVICE_URL` (8113), `PROCUREMENT_SERVICE_URL` (8114), `VULNERABILITY_REGISTRY_SERVICE_URL` (8120), `IT_ON_CALL_SERVICE_URL` (8119),
`thinklab.alerting.scheduler-enabled` (env `THINKLAB_ALERTING_SCHEDULER_ENABLED`, default true: turn it off for an instance that only
serves the API), `tick` (5s) and `concurrency` (5 tenants at a time). The webhook addresses are environment variables named in the rules
(`THINKLAB_ALERT_HOOK_<NAME>`, an https address); `THINKLAB_ALERTING_INSECURE_HOSTS` lists hosts that may be plain http (a test double only).

Do not put personal data in a rule name: it is stored with the rule.

## Architecture decisions

001 hexagonal architecture · 005 UUID identity sovereignty and audit tracing · 013 BIAN conventions · 019 HTTP 409 for state conflicts ·
030 one alert and one incident per outage, found by polling · 031 upstreams through public routes · 032 staff only · 033 guarded writes and
unique backstops · 034 reopen a resolved alert when the check flaps · 035 maintenance windows · 036 webhook notices and escalation · 037 alert on broken promises · 038 alert on agreements about to end · 039 alert on licences over their limit · 040 alerts are classified from a fixed list · 041 alert on recovery plans that stop being ready · 042 alert on cloud resources that go missing · 043 alert on purchase orders that are late · 044 alerting reads the promises contract · 045 the people on call, and vulnerabilities past their deadline · 046 events when the status changes.

## Shared code

The RFC 7807 error answers (`GlobalExceptionHandler`), the Hash Token Registry client and the clock come from
`micronaut-thinklab-service-kit` (its ADR-006). The HTTP status of a business error is the last three digits of its
code, so a new exception needs no mapping here.

## License

Licensed under the [PolyForm Strict License 1.0.0](LICENSE): you may read and use this software for noncommercial purposes only. Modifying it, creating derivative works, redistributing it and any commercial use are not permitted without a separate written license. This software is not open source.
