# API reference

Base /api. JSON requests/responses. Auth responses contain token, email and role. JWT lifetime one hour; use Authorization: Bearer TOKEN. User ownership is enforced server-side; admins can inspect all jobs. Other users' job IDs return 404. Admin worker detail requires ADMIN; all authenticated users can see aggregate active count.

| Method | Path | Meaning |
|---|---|---|
| POST | /auth/register | Register, 201 |
| POST | /auth/login | Authenticate, 200 |
| POST | /jobs | Submit, 202 |
| GET | /jobs?status=&type=&query=&order=newest&page=0&size=20 | Filter paginated jobs by status/type/UUID prefix; sort newest or oldest |
| GET | /jobs/{id} | Job and events |
| GET | /jobs/history | Owner-scoped 14-day UTC completion and dead-letter event counts |
| GET | /jobs/stats | Owner-scoped counts, success rate and average completion duration |
| GET | /jobs/worker-count | Active worker count |
| POST | /jobs/{id}/cancel | Cancel queued, scheduled or retrying job |
| POST | /jobs/{id}/replay | Reset failed/dead-letter job for another execution |
| GET | /workers | Admin-only worker monitoring |

Registration/login: email and password. Submit: type, priority (LOW/NORMAL/HIGH), payload object, optional ISO-8601 scheduledAt, optional maxRetries (0–10, defaults to 3).

| Type | Example payload | Output |
|---|---|---|
| CSV_SUMMARY | {"csv":"a,b\\n1,2"} | rows, headers, nonempty counts |
| TEXT_ANALYSIS | {"text":"hello hello"} | total/unique words, top frequency |
| JSON_TRANSFORM | {"json":"{\"x\":1}"} | valid JSON and pretty representation |
| SHA256 | {"text":"abc"} | hexadecimal SHA-256 |
| AGGREGATE | {"values":[1,2,3]} | count, sum, min, max, average |

Payload max 100,000 serialized characters; aggregate 1–10,000 entries. Submission validates shape; handler errors such as malformed JSON or nonnumeric aggregates demonstrate asynchronous failure. Standard errors include 400 invalid input, 401 unauthenticated, 403 insufficient role, 404 unknown/inaccessible job, 409 invalid state or duplicate email. Swagger UI is served from producer /swagger-ui/index.html; OpenAPI JSON /v3/api-docs.
