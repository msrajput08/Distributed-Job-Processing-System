# Architecture

## Components
- common: entities, repositories, lifecycle service, Redis stream primitives and job handlers.
- producer: Spring Security JWT, HTTP controllers, owner-scoped job service, dispatcher and administration.
- worker: independent Spring Boot process, configurable thread pool, Redis group readers and heartbeats.
- frontend: React SPA with same-origin API proxy.

## Lifecycle
```mermaid
stateDiagram-v2
 [*] --> SCHEDULED
 [*] --> QUEUED
 SCHEDULED --> QUEUED
 SCHEDULED --> CANCELLED
 QUEUED --> CANCELLED
 QUEUED --> PROCESSING
 PROCESSING --> COMPLETED
 PROCESSING --> RETRYING
 RETRYING --> QUEUED
 RETRYING --> CANCELLED
 PROCESSING --> FAILED
 FAILED --> DEAD_LETTER
 FAILED --> QUEUED
 DEAD_LETTER --> QUEUED
```
FAILED is recorded as an event before terminal DEAD_LETTER within one transaction. RETRYING delays 5, 10, 20, 40, 80, 160, then up to 300 seconds. maxRetries excludes the first attempt. Manual replay resets the attempt counter and retains historical events.

## Dispatch and recovery
Database insert commits before publication. A one-second dispatcher scans due jobs, transitions scheduled/retrying jobs to QUEUED, sends UUIDs and marks publication time. Failure to publish leaves the record eligible. Queued work older than 60 seconds is republished. A failure between XADD and marking causes a harmless duplicate message under the database claim model. Streams are separated by priority; each uses group jobflow-workers. Worker threads read HIGH then NORMAL then LOW with no global ordering promise.

Worker claim locks the row and requires QUEUED and due. The transaction writes PROCESSING, attempt number, token and lease. Execution happens outside the lock. Finalization checks the token and current status before writing results. A crashed worker's lease expires after 120 seconds; dispatcher schedules retry or dead letter. XPENDING and XCLAIM reclaim entries idle at least 130 seconds. Acknowledgement occurs after state is committed; entries are deleted after acknowledgement. Duplicate or obsolete messages that cannot acquire a claim are acknowledged; DB recovery remains authoritative.

Dead-letter rows are the canonical replay queue; dispatcher also publishes a Redis notification to jobflow:dead-letter. Redis notifications may duplicate. Replay uses the existing DB record rather than consuming a Redis notification.

Worker IDs are per process start; heartbeat every five seconds, inactive after 30 seconds. Successful and failed counters count execution attempts, not distinct jobs. No external effects are performed by handlers, so duplicate computation is safe; the token prevents stale writes. This is at-least-once delivery with idempotent state updates, not exactly-once execution.

## Dashboard analytics and search
Owner-scoped queries provide paginated UUID-prefix search and stable createdAt/id sorting. The execution-history endpoint aggregates completed and dead-letter events by UTC date over 14 days. The frontend rejects stale polling responses after route/filter changes. Current-status dashboard metrics and historical event counts intentionally differ when a job is replayed.

## Operational boundaries
One producer baseline, local deployment, short bounded payloads, no arbitrary code execution. No dedicated outbox, no distributed transaction, no automatic retention or strict starvation prevention. See README for production hardening.
