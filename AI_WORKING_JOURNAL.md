# AI working journal

Entries describe this collaboration. Candidate review and sign-off belong to the candidate.

## Planning and foundation · 1 December 2026
The candidate asked for the brief to be analyzed, a phased build plan, and a test gate before pushing. The assistant initially suggested .NET, then revised the recommendation to Java 21 and Spring Boot after checking the local toolchain. The candidate asked to proceed with the phased plan. The assistant selected file-backed H2 to preserve records across restarts without a separate database installation. The private push destination is being confirmed.

## Intake and access
The assistant implemented owner-scoped submission and reads. The first HTTP acceptance run exposed a stale CSRF token in the test client. The client now obtains a fresh token for each write. Maven verification passed, and the packaged API passed validation, owner isolation and restart persistence checks. The candidate supplied the remote and explicitly approved public source with local-only app execution.

## Officer lifecycle
The API walkthrough uncovered a queue failure caused by reading fields directly from a transaction proxy. The assistant moved repository access behind service methods and reran both suites against the packaged server. Concurrent pickups yielded one success and one conflict. Owner-only replies, stale commands, reserve redaction, settlement, rejection and immutable decisions passed.

## Team reporting
The assistant used database aggregates for a single shared team. The dashboard test created MYR and SGD claims, counted the missing SGD estimate, then closed the MYR claim for 1,600 after a 2,000 reserve. Only the MYR exposure fell, officer workload fell and the seven-day settled count rose. All three HTTP scenarios and Maven verification passed.

## Kafka delivery
The assistant kept the decision and pending event in the same transaction. A real broker test stopped publication, confirmed immediate owner access to the decision, started Kafka, replayed the same event and observed both offsets consumed. The first inspection used the wrong H2 test credentials. After correcting the test configuration, the database contained exactly one notice. Maven verification and all HTTP scenarios passed as well.

## Shared Angular workspace
The assistant wired one Angular app to the real API and used separate browser sessions for a claimant and an officer. The production build succeeded. The browser run observed a new claim through polling, a reserve change, an information request and reply, a settlement and its delivered Kafka notice. It also exercised rejection and checked the queue on a narrow screen. Both sessions completed without a page exception.

## Handoff and release check
The candidate asked to continue the build and push only tested changes. The assistant added a repeatable motor-claim fixture and a single check command. The first clean run revealed a slow Kafka archive download, so the installer now tries the Apache distribution mirror first and falls back to the archive. The clean rerun verified the pinned SHA-512 digest.

From a fresh copy of the staged files, Maven verification, four HTTP scenarios, Kafka outage/replay, the Angular production build and the two-session Chrome walkthrough all passed. A separate rehearsal started the services with the README commands, checked both health URLs and confirmed two fixture runs reused one open case. npm reported ten moderate advisories in development tooling and zero production advisories. No public app deployment was performed.

Timing evidence (Kuala Lumpur, 1 Dec 2026): the local build began around 15:49 and the initial browser check completed around 16:04. The final handoff resumed in a later session and was checked around 23:00. These observations exclude the intervening break and are not a complete candidate time log.
