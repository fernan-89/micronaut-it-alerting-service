# ADR-045: The People on Call, and Vulnerabilities Past Their Deadline

## Status
Accepted. Refines ADR-036 ("no email, paging or per-person routing").

## Context
A webhook tells a channel. Nobody in particular is called, and nobody after them. `it-on-call` now does that for an incident. The vulnerability registry answers the
promises contract (ADR-044).

## Decision
- A rule may name an **on-call schedule**. When its alert is OPEN and its incident exists, alerting asks `it-on-call` to call about that incident, and nothing more:
  the turns, the levels and when to stop are of that service.
- It goes through the same **claim** as the notices, under `ON_CALL_<cycle>`: one instance asks, once per cycle of the outage. It is tried 20 times, 30 seconds
  apart, and not 3: a webhook that fails has a second one behind it, and this has nobody.
- **A conflict is an answer and not a failure**: somebody took the incident, or the schedule was made inactive. It is marked as not needed.
- A maintenance window silences it, as it does the notices.
- The schedule is **not checked when the rule is written**. One that does not exist is a failure on the alert (HTTP 404), where whoever reads the alert sees it.
- `VULNERABILITY` is one more source of ADR-044: an entry in the configuration and a line in the list of the domain. Its class is `PROTECTION`.

## Consequences
- Asking twice calls once, because `it-on-call` answers with the open call of the incident.
- `escalateTarget` stays: it needs no schedule, and an installation without `it-on-call` still has it.
- After ten minutes without an answer nobody is called, and the alert says why.
