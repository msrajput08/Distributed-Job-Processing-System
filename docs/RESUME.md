# JobFlow — resume project

- Developed a Java 21/Spring Boot distributed background-job platform using PostgreSQL, Redis Streams consumer groups, JWT-secured REST APIs and a React monitoring dashboard with job filtering and execution analytics.
- Implemented scheduled and priority-based execution, database-backed idempotency, exponential-backoff retries, dead-letter replay, and worker heartbeat monitoring; validated producer-worker processing, Redis outage recovery, and worker restart with two Docker worker replicas.
- Automated Maven/JUnit/Mockito and frontend CI checks, with 19 passing unit tests and live integration scenarios; benchmarked 100 SHA-256 jobs with eight concurrent clients and two worker replicas at 47.65 jobs/second in a recorded CI run.

Evidence: [run #3](https://github.com/msrajput08/Distributed-Job-Processing-System/actions/runs/48589599632), [run #10](https://github.com/msrajput08/Distributed-Job-Processing-System/actions/runs/48590058378), [run #11](https://github.com/msrajput08/Distributed-Job-Processing-System/actions/runs/48590436420). The benchmark is a specific lightweight workload, not a production SLA. Do not claim exactly-once processing or unsupported security/coverage metrics. See docs/TESTING.md for verification details.
