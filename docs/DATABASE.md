# Database

Schema: db/init.sql. PostgreSQL is the source of truth.

| Table | Key | Important columns |
|---|---|---|
| accounts | id UUID | unique email, BCrypt password_hash, role |
| jobs | id UUID | owner_id, type, priority, status, payload, result, error, attempts, max_retries, created_at, updated_at, due_at, published_at, started_at, finished_at, lease_until, execution_token, worker_id, duration_ms, version |
| job_events | id identity bigint | job_id, occurred_at, status, message, worker_id |
| workers | id varchar | heartbeat, successful, failed |

Foreign keys: jobs.owner_id → accounts.id; job_events.job_id → jobs.id.
Indexes: jobs(owner_id,created_at), jobs(status,due_at,published_at), jobs(status,lease_until), job_events(job_id,id). Email unique constraint prevents duplicate accounts.

Claims and completion use SELECT FOR UPDATE through JPA pessimistic locking. @Version adds optimistic version tracking. Lifecycle changes and events share transactions. Worker heartbeat uses a PostgreSQL upsert; completion counters use atomic updates. Payload and result are JSON serialized into text fields for straightforward ORM mapping.

Initialization runs only for a new PostgreSQL volume. Preserve existing volumes unless deliberately resetting a test environment. Future schema evolution should use versioned migrations.
