# Claims Desk

A local claims workspace for motor and property incidents. A claimant reports damage, follows the timeline, answers questions and receives a decision. An officer takes a claim, estimates its reserve and settles or rejects it. Both use one Angular app. Staff can also see backlog, workload by officer, seven-day closures and open reserves by market and currency.

## Start locally

Use JDK 21, Node 24.10 or a compatible Node 24.x release, npm, Bash, curl, tar and shasum. The first run downloads Maven, npm packages and Kafka. Python 3.9+ is used by the checks and optional demo setup. Browser checks use installed Google Chrome. Select the JDK in each terminal on macOS with `export JAVA_HOME="$(/usr/libexec/java_home -v 21)"`.

From the repository root, run these in **three separate terminals**.

| Process | Command |
| --- | --- |
| Kafka | `./scripts/kafka` |
| Spring Boot API | `cd backend && ./mvnw spring-boot:run` |
| Angular | `cd frontend && npm ci && npm start` |

Open **[Claims Desk](http://127.0.0.1:4200)**. The [API health endpoint](http://127.0.0.1:8080/api/health) returns `{"status":"up"}`. Kafka uses loopback ports 9092 and 9093. Stop each process with Ctrl+C. Normal restarts reuse the H2 file in `backend/data` and the broker state in `.local/broker`. To start with empty demo data, stop all three and move those two directories to backups. Start the three processes again.

## Five-minute demo

Use separate browser sessions for Alex Tan (claimant) and Mira Chen (officer). The selector signs in to a fictional local account. Sam Lim is a second claimant and Lee Wong a second officer. API demo usernames are `alex`, `sam`, `mira`, `lee`; each uses `demo-<username>`. The API enforces role and ownership on the server. These published demo credentials are intended only for loopback use.

1. As Alex, report a property claim in Malaysia for MYR 3,000. Leave Mira’s queue open to observe it refresh within the ten-second polling interval.
2. As Mira, take the claim and set a MYR 2,000 reserve. Ask which room was damaged. Alex refreshes the claim, answers the question, and Mira refreshes to see the response.
3. As Mira, settle for MYR 1,600 and explain the decision. Alex refreshes to see it. A later refresh shows the delivered notice. Closing the claim removes the MYR 2,000 reserve from open exposure and increments settlements.
4. From the repository root, run `python3 scripts/seed_demo.py` to prepare Sam’s fictional Singapore motor claim in Mira’s queue. Run it again to reuse the same open example. Reject it as Mira and sign in as Sam to read the reason. The dashboard counts this separately as a rejection.

## Verification

From the repository root, run **`./scripts/check`** before pushing. The check fails on the first unsuccessful stage. It packages the API, uses temporary file databases and loopback ports, installs the locked frontend dependencies, builds the Angular production bundle and drives real Chrome against the local services. It leaves the normal demo database untouched. To rerun a stage separately:

| Command | Evidence |
| --- | --- |
| `cd backend && ./mvnw verify` | Spring application context, schema compatibility and executable JAR |
| `python3 checks/api.py` | HTTP validation, authorization, ownership, restart persistence, pickup race, request/reply, settlement, rejection and dashboard arithmetic |
| `./scripts/kafka install && python3 checks/kafka_delivery.py` | Decision readable during broker outage, subsequent delivery, replayed event consumed twice and exactly one persisted notice |
| `cd frontend && npm ci && npm run build && npm test` | Production build and two independent browser sessions covering both decisions, a delivered notice, polling and a mobile-width layout |

The last three commands expect the JAR from the Maven step. If using Playwright’s bundled Chromium instead of Chrome, run `npx playwright install chromium` inside `frontend` and set `PW_CHANNEL=chromium`.

## How the workflow holds together

One Spring Boot service owns the API, transactions and state machine. File-backed H2 keeps local startup reproducible. The backend owns request and response shapes in `ClaimApi`, `WorkflowApi` and `Dashboard`. The frontend models and the shared API client are in `frontend/src/app/core.ts`.

- **Claims.** Submission enters the unassigned queue. Pickup starts review. An officer can ask a question and the owner’s reply returns it to review. Settlement and rejection close the claim. Reads are owner-scoped for claimants. Updates check the caller, expected version and current state under a database row lock.
- **Reporting.** The dashboard reads committed data. Open exposure sums officer estimates for open claims by market and currency. Missing estimates have their own count. Seven-day closure totals use decision time. Market mappings and data are illustrative.
- **Events.** A decision, timeline entry and pending event are committed together. A background worker publishes to `claims.decisions.v1` and marks the event sent after acknowledgement. The consumer writes one notice per event before acknowledging its offset. A retry can repeat the message without duplicating the notice. The HTTP decision is available independently of delivery.
- **Scope.** One team, six demo markets, two roles and a single local JVM. Settlement records a decision without initiating payment. Production identity, document attachments, FX conversion and multi-node operations are deferred.

The [AI working journal](AI_WORKING_JOURNAL.md) records actual implementation decisions, failures and checks.
