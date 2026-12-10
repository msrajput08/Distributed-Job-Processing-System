# Testing and verification

## Evidence from GitHub Actions, 10 December 2026

- [Run #2](https://github.com/msrajput08/Distributed-Job-Processing-System/actions/runs/48581858979): Java and frontend passed; Docker startup failed because frontend health probe was unhealthy. Logs did not establish the exact IPv6 resolution cause. Explicit IPv4 probe and Nginx listener/proxy corrections were applied.
- [Run #3](https://github.com/msrajput08/Distributed-Job-Processing-System/actions/runs/48589599632): all three jobs succeeded; six containers healthy (PostgreSQL, Redis, producer, two workers, frontend); expanded smoke assertions passed.
- [Run #10](https://github.com/msrajput08/Distributed-Job-Processing-System/actions/runs/48590058378): backend 19 tests, zero failures/errors/skips; npm ci, production npm audit (zero reported vulnerabilities), ESLint and Vite build passed; Docker startup, API smoke, Nginx/proxy checks and benchmark passed. Chromium installation failed because ubuntu-latest resolved to Ubuntu 26.04, unsupported by the pinned Playwright version.
- [Run #11](https://github.com/msrajput08/Distributed-Job-Processing-System/actions/runs/48590436420): backend, frontend, Docker, enhanced API integration (including server search, sorting, 14-day history), proxy and benchmark passed; same browser setup failure. Integration runner now pinned to Ubuntu 24.04.
- [Run #13](https://github.com/msrajput08/Distributed-Job-Processing-System/actions/runs/48590952088) and [run #14](https://github.com/msrajput08/Distributed-Job-Processing-System/actions/runs/48591408093): backend, frontend, production npm audit, Docker, API integration, live worker kill/reclaim, PostgreSQL restart, proxy and benchmark passed. Chromium installed successfully on Ubuntu 24.04. The browser test reached mobile navigation but timed out because it queried the visible text "Menu" as an accessible name; the actual button has aria-label="Toggle navigation". The test now locates the correct accessible name and additionally asserts mobile sidebar opening, closing and navigation. All earlier assertions are retained.
- [Latest CI](https://github.com/msrajput08/Distributed-Job-Processing-System/actions): includes the browser workflow, real worker kill and recovery test, PostgreSQL restart, and evidence upload. Consult actual job outcomes rather than assuming these new checks passed.

## Automated test coverage

19 unit tests across four suites: JobHandlersTest (8), JobLifecycleTest (6), JobServiceTest (3), AuthControllerTest (2). They cover five real handlers, validation, state transitions, claims, stale completion fencing, retries, DLQ, abandoned lease, ownership and authentication.

Live smoke scenarios: all five handlers, authorization and ownership, invalid payloads, schedule, cancellation, automatic retry/exhaustion, DLQ notification and replay, concurrent submissions, duplicate Redis delivery, Redis outage/restart, worker stop/restart, admin monitoring, global UUID-prefix search, sorting and execution history. The browser script exercises actual UI registration, submission, checksum result, deep-link reload, logout, protected route, administrator login and mobile navigation.

The crash-recovery integration test uses a temporary PostgreSQL trigger to delay completion in a disposable database, kills a worker after PROCESSING is committed, then checks retry on the other worker, reclaim and acknowledgement of the pending Redis entry and result persistence across a PostgreSQL restart. It does not change production handlers or weaken lease timing. This test passed in runs #13 and #14.

## Benchmark observations

| Run | Workload | Jobs | Clients | Worker replicas / threads | Jobs/s | Mean recorded execution duration |
|---|---|---:|---:|---|---:|---:|
| #10 | SHA-256 of abc | 100 | 8 | 2 / 2 per replica | 47.65 | 12.36 ms |
| #11 | SHA-256 of abc | 100 | 8 | 2 / 2 per replica | 38.64 | 18.62 ms |
| #13 | SHA-256 of abc | 100 | 8 | 2 / 2 per replica | 63.74 | 12.64 ms |
| #14 | SHA-256 of abc | 100 | 8 | 2 / 2 per replica | 29.71 | 27.50 ms |

Run #10 elapsed 2.0986 s. Runner environment from its actual uploaded environment.txt: Linux x86-64 (7.0.0-1020-azure), AMD EPYC 9V45, 4 vCPUs, 15 GiB RAM. PostgreSQL 16 and Redis 7.4 Compose images. Raw benchmark.json and environment.txt are in [run #10 verification-evidence](https://github.com/msrajput08/Distributed-Job-Processing-System/actions/runs/48590058378/artifacts/16426737109). Run #11 values are in the integration log. Throughput includes job submission, asynchronous processing and polling; duration is recorded between claim and completion, not end-to-end latency. Do not generalize this to larger payloads or maximum production capacity.

## Reproduction

Run mvn -B verify; frontend npm ci, npm audit --omit=dev --audit-level=high, npm run lint, npm run build. Configure .env and start docker compose up --build -d --wait --scale worker=2. Run COMPOSE_TESTS=1 python3 scripts/smoke.py (export admin variables for admin assertions). Run python3 scripts/crash_recovery.py only in a disposable environment with two worker containers. Run python3 scripts/load.py --jobs 100 --clients 8. For browser reproduction use a supported Chromium host, install Playwright 1.56.1 and supply PLAYWRIGHT_MODULE pointing to its index.mjs; export admin credentials and run node scripts/browser.mjs. CI uploads the screenshots and benchmark JSON as verification-evidence.

## Remaining limitations

No Java dependency CVE scanner, full penetration test, comprehensive cross-browser/device QA, high-volume soak test, production security configuration, or test coverage percentage is claimed. Production npm audit is a dependency check, not a security guarantee. CI tests and benchmark are reproducible evidence only for the checked commits and test conditions.
