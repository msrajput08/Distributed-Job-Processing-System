# Testing and verification

## Status at initial implementation
No Java build, frontend build, Docker execution, integration test or benchmark was observed locally. The environment had Java 21 and Node 22 but no Maven, Docker, PostgreSQL or Redis and could not resolve external package repositories. GitHub Actions is configured; consult the actual workflow run and logs for evidence. No numeric coverage or performance is claimed.

## Automated test definitions
- JobHandlersTest: real checksum, text analysis, CSV, aggregation, JSON and validation cases.
- JobLifecycleTest: transitions, duplicate claims/finalization, retries, dead letter, abandoned lease, scheduled and cancelled jobs.
- JobServiceTest: creation, ownership, validation.
- AuthControllerTest: BCrypt, signed JWT and invalid login.
- scripts/smoke.py: live HTTP test for unauthenticated/forbidden access, separate account ownership, checksum, retry exhaustion, replay, scheduling, cancellation and concurrent submissions. COMPOSE_TESTS=1 adds Redis duplicate delivery and worker stop/restart; admin credentials enable worker count assertions.
- scripts/load.py: real end-to-end throughput and mean handler duration; prints client environment and concurrent clients.

## Reproduction
Run mvn -B verify, then frontend npm install, npm run lint, npm run build. Configure .env and start docker compose up --build -d --scale worker=2. Run python3 scripts/smoke.py from root. To test Compose-specific steps, export admin credentials if desired and set COMPOSE_TESTS=1.

## Remaining verification
Actual worker crash during PROCESSING and lease recovery in live services, pending entry reclaim, Redis publication outage/recovery, concurrent multiworker utilization, browser interactions, mobile responsiveness, visual screenshots, dependency security audit, benchmark and CI outcome. The unit test simulates an expired lease; it is not evidence of a real process interruption mid-handler. The live stop/restart script checks queued-work recovery rather than a crash during processing.

For a benchmark, record CPU/RAM, OS, Java version, DB/Redis versions, worker replicas/concurrency, job mix and payload size alongside load.py output. Do not use unmeasured resume metrics.
