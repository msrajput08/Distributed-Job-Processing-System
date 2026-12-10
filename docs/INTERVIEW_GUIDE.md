# Interview guide

Start with the HTTP submission → database → Redis stream → worker → fenced completion → dashboard path. Explain tradeoffs rather than claiming production-grade guarantees. Demonstrate only after verifying a running deployment.

### 1. What problem does JobFlow solve?
It decouples submission from processing so HTTP requests can return while workers execute tasks.

### 2. Why separate producer and worker?
They have different responsibilities and worker replicas can scale without increasing API replicas.

### 3. Why Java 21 and Spring Boot?
They provide a familiar typed stack, dependency injection, JPA, security and application configuration.

### 4. Why Redis Streams?
Streams retain records and support consumer groups, acknowledgement and pending-entry recovery without adding another broker.

### 5. Why PostgreSQL as well?
It stores durable ownership, job state, results, histories and worker counters.

### 6. What is a consumer group?
A set of consumers sharing deliveries from a stream; each group tracks pending entries.

### 7. What is XREADGROUP?
It reads stream entries for a named group and consumer. The worker reads new entries using lastConsumed.

### 8. What is XPENDING?
It inspects entries delivered to consumers but not yet acknowledged.

### 9. What is XCLAIM?
It transfers idle pending entries to a new consumer for recovery.

### 10. When do you acknowledge?
After durable processing state commits, or when the DB state proves the message cannot claim work.

### 11. Is delivery exactly once?
No. Redis delivery is at least once; computations may repeat, but fenced state updates reduce duplicate effects.

### 12. How are duplicates prevented?
A pessimistic row lock checks QUEUED and due before changing to PROCESSING, and a per-attempt execution token fences completion.

### 13. What if a worker crashes?
The fixed lease expires and the dispatcher transitions the job to a retry or DLQ; idle pending messages can be reclaimed.

### 14. What if Redis is down?
Jobs remain in PostgreSQL; the dispatcher retries unmarked or stale queued publications.

### 15. Is the dispatcher a transactional outbox?
It is outbox-style scanning of the job table, not a separate transactional outbox table.

### 16. What if XADD succeeds but marking fails?
The job may be republished; duplicate-resistant claim logic protects state.

### 17. How are priorities implemented?
Three streams and preferential high-to-low polling. It does not guarantee strict global ordering or fairness.

### 18. How does scheduling work?
A future dueAt produces SCHEDULED state; the dispatcher moves due records to QUEUED.

### 19. How is backoff calculated?
Five seconds times a power of two, capped at 300 seconds.

### 20. What does maxRetries mean?
It excludes the first attempt; maxRetries=2 allows three execution attempts.

### 21. What is the DLQ?
Terminal dead-letter rows are the canonical queue, and Redis receives separate notifications.

### 22. How is replay handled?
Authorized users reset the existing record's attempt count and due time while preserving history.

### 23. What happens to permanently malformed payloads?
They exhaust retries and enter DEAD_LETTER; replay without correcting input fails again.

### 24. Can users cancel processing jobs?
No. Only scheduled, queued or retrying jobs may be cancelled.

### 25. How are job handlers implemented?
A bounded switch selects CSV summary, text analysis, JSON transformation, SHA-256 or numerical aggregation.

### 26. Why avoid arbitrary shell commands?
They create serious execution and isolation risks; fixed handlers keep scope understandable and safe.

### 27. What is BCrypt?
A salted adaptive password hashing function; raw passwords are not stored.

### 28. How does JWT authentication work?
The producer signs a one-hour HS256 token with subject and role claims; Spring Security validates protected requests.

### 29. How do you enforce ownership?
The service checks the authenticated UUID against the job owner; admins are exempt.

### 30. Why return 404 for another user's job?
It avoids exposing whether a private job ID exists.

### 31. How do you manage concurrency?
Each worker has a bounded thread pool; multiple consumers and replicas compete for queued deliveries.

### 32. Why use a database row lock?
It serializes claims and state transitions for one job without holding a lock during execution.

### 33. How are workers monitored?
Each process registers an ID, sends heartbeats every five seconds and records attempt counters.

### 34. How is success rate calculated?
Completed divided by completed plus failed/dead-letter jobs, based on current status.

### 35. How would you test fault tolerance?
Unit-test lease expiry and duplicate claims; run real stop/restart, Redis outage and duplicate-delivery scenarios in Compose.

### 36. What did you benchmark?
CI run #10 measured 47.65 jobs/s for 100 tiny SHA-256 jobs, eight clients and two worker replicas; run #11 measured 38.64 jobs/s. These observations do not establish maximum throughput or a production SLA.

### 37. What are key limitations?
Fixed leases, one producer baseline, no production TLS/rate limits/retention, UUID-prefix search rather than arbitrary full-text search, and no comprehensive production security assessment.

### 38. How would you improve the system?
Add renewable leases, a dedicated outbox, fair scheduling, versioned migrations, retention and production security after measuring need.
