# JobFlow — Distributed Job Processing System

A Java 21 and React application for submitting, scheduling and monitoring background jobs. The API and worker are separate Spring Boot processes; multiple worker replicas share Redis Streams consumer groups and PostgreSQL state.

**Verification evidence:** [Run #14](https://github.com/msrajput08/Distributed-Job-Processing-System/actions/runs/48591408093) passed 19 Java unit tests, locked frontend installation, production npm audit, frontend lint/build, Docker startup, live API scenarios, worker crash and pending-message recovery, PostgreSQL persistence, proxy checks and benchmark. Chromium ran successfully; the remaining mobile browser assertion used the wrong accessible button name and has been corrected without changing application behavior. See [testing status](docs/TESTING.md) and [latest CI results](https://github.com/msrajput08/Distributed-Job-Processing-System/actions).

## Problem

Long-running work should not block HTTP requests. JobFlow accepts a bounded payload, persists the request, returns HTTP 202 and processes it independently. A polling dispatcher recovers unpublished work, worker leases protect execution state, and bounded retries isolate failures.

## Features

- User registration, BCrypt passwords, expiring JWTs and owner-scoped REST APIs.
- Five actual handlers: CSV summaries, text statistics, JSON validation and pretty-printing, SHA-256, numerical aggregation.
- Future scheduling, three priority queues, cancellation before execution, retry and dead-letter replay.
- Redis Streams consumer groups, duplicate-resistant database state transitions, pending entry reclamation, heartbeat monitoring.
- React dashboard, status distribution, 14-day UTC execution history, global UUID-prefix search, newest/oldest sorting, input/result inspection and recent activity.
- Docker Compose, PostgreSQL initialization, OpenAPI UI, unit tests and executable integration scripts.

## Stack

Java 21 · Spring Boot 3.5 · Spring Security · JPA/Hibernate · Maven · PostgreSQL 16 · Redis 7.4 · React 19 · Axios · React Router · Vite · Docker · GitHub Actions.

## Architecture

```mermaid
flowchart LR
  UI[React dashboard] --> API[Spring Boot producer API]
  API --> DB[(PostgreSQL)]
  API --> D[Scheduled dispatcher]
  D --> DB
  D --> Q[(Redis priority streams)]
  Q --> W1[Worker replica 1]
  Q --> W2[Worker replica 2]
  W1 --> DB
  W2 --> DB
  D --> DLQ[(Dead-letter notification stream)]
```

The database is authoritative. The dispatcher polls due jobs, publishes their UUID, and records publication time. An unmarked publication is retried; old queued jobs are also republished after 60 seconds to recover lost delivery. Workers acquire a row lock to transition QUEUED → PROCESSING, then release it before executing a pure handler. A unique execution token fences completion; result, state, history and counters commit before XACK. Delivery is **at least once**, not exactly once.

## Quick start

Prerequisites: Docker Engine/Desktop with Compose v2. Clone this repository.

```sh
git clone https://github.com/msrajput08/Distributed-Job-Processing-System.git
cd Distributed-Job-Processing-System
cp .env.example .env
```

Edit .env: set DATABASE_PASSWORD to a strong password and JWT_SECRET to at least 32 random bytes (e.g. output of openssl rand -hex 32). For admin monitoring, set ADMIN_EMAIL and ADMIN_PASSWORD before first boot. Admin password must contain at least 12 characters and no more than 72 UTF-8 bytes.

```sh
docker compose up --build -d --scale worker=2
docker compose ps
docker compose logs -f producer worker
```

Dashboard: http://localhost:3000  
Swagger: http://localhost:8080/swagger-ui/index.html  
Health: http://localhost:8080/actuator/health

Register a user, open Submit job, load the sample payload, submit, and open the job detail. Use an invalid JSON string inside a JSON_TRANSFORM payload or nonnumeric AGGREGATE value to demonstrate retries and dead-letter replay. Replay does not change the original payload, so a permanently invalid job will fail again.

Stop containers without deleting state: docker compose down. Reset a disposable environment only: docker compose down -v (destroys both volumes).

## Local development without Docker

Install Java 21, Maven 3.9+, Node 22, PostgreSQL 16 and Redis 7+. Create a PostgreSQL database and user named jobflow; grant the user ownership and apply db/init.sql once. Start Redis on localhost:6379. Export DATABASE_PASSWORD, JWT_SECRET and any optional admin variables in the shell. Set DATABASE_URL and REDIS_HOST when nondefault.

```sh
mvn -B clean package
java -jar producer/target/producer-1.0.0.jar
# Separate terminal with database/Redis environment:
java -jar worker/target/worker-1.0.0.jar
# Separate terminal:
cd frontend
npm ci
npm run dev
```

Vite serves the frontend and proxies /api to localhost:8080. Additional local workers require unique SERVER_PORT values; Compose replicas do not expose worker ports to the host.

## API examples

Register: POST /api/auth/register with JSON {"email":"user@example.com","password":"your-password"}.
Send the returned token in Authorization: Bearer TOKEN for protected requests.

```json
{"type":"SHA256","priority":"HIGH","payload":{"text":"abc"},"maxRetries":2}
```

POST /api/jobs accepts the example above. GET /api/jobs/{id} returns the job and its history. See [API reference](docs/API.md) for all routes and payloads.

## Data model

accounts 1 → many jobs; jobs 1 → many job_events; workers hold heartbeat and attempt counters. See [database](docs/DATABASE.md) for fields and indexes.

## Tests

```sh
mvn -B verify
cd frontend && npm ci && npm run lint && npm run build
# From repository root, after starting Docker services:
python3 scripts/smoke.py
COMPOSE_TESTS=1 python3 scripts/smoke.py
python3 scripts/crash_recovery.py # disposable Compose stack only
python3 scripts/load.py --jobs 100 --clients 8
```

For the optional admin assertions export ADMIN_EMAIL and ADMIN_PASSWORD before executing the smoke script. The integration script creates disposable accounts and jobs; run only on a development/test environment. GitHub Actions defines backend, frontend and Compose integration jobs. See the [Actions tab](https://github.com/msrajput08/Distributed-Job-Processing-System/actions) for actual run outcomes.

## Measured performance

A real CI benchmark of 100 SHA-256 jobs (`abc` payload), two worker replicas (two threads each), eight client threads: run #10 measured 47.65 jobs/s, 12.36 ms mean recorded execution duration, and 2.10 s elapsed. Run #11 measured 38.64 jobs/s and 18.62 ms mean recorded execution duration. These are single-run lightweight workload observations, not capacity guarantees. See [testing](docs/TESTING.md) for environment and evidence.

## Screenshots

The CI browser test captures actual Chromium screenshots of the submit form, completed job, overview, worker monitoring and mobile overview. The workflow uses Ubuntu 24.04, which successfully ran Chromium in runs #13 and #14. Those runs captured four desktop screenshots before the mobile locator failure; the corrected test preserves those checks and adds explicit mobile sidebar assertions. Successful captures are uploaded as the `verification-evidence` artifact on the corresponding [Actions run](https://github.com/msrajput08/Distributed-Job-Processing-System/actions). No fabricated images are used.

## Limitations and next steps

- No exactly-once external side effects. Handlers are intentionally pure and small; fixed 120-second leases are not suitable for unrestricted long-running tasks.
- The DB recovery scanner is an outbox-style alternative, not a dedicated transactional outbox table. Duplicate notifications can occur. One producer replica is the supported baseline.
- Priority is preferential, not strict globally; continuous high-priority load can starve lower priorities.
- PostgreSQL initialization is for new volumes; introduce versioned Flyway migrations before evolving existing production schemas.
- No rate limiting, refresh tokens, password reset, email verification, TLS termination or production secrets manager; use localhost development defaults only.
- Redis DLQ notification stream and database history require retention policy for long-running deployments; replay is DB-driven.
- Dashboard recent activity shows the latest eight jobs; a separate owner-scoped 14-day chart counts completed and dead-letter events. Search uses UUID prefixes across all matching rows; sorting is newest/oldest.
- npm dependency lockfile is committed and CI/Docker use npm ci. The production npm audit passed; this is not a comprehensive security certification.
- Real API integration, worker interruption recovery, pending-entry reclamation, database restart persistence and lightweight benchmarks passed. Check the latest CI for the corrected mobile browser assertion.

## Documentation

[Architecture](docs/ARCHITECTURE.md) · [API](docs/API.md) · [Database](docs/DATABASE.md) · [Testing](docs/TESTING.md) · [Interview guide](docs/INTERVIEW_GUIDE.md) · [Resume](docs/RESUME.md)
