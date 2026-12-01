# AI-assisted development journal

This journal records my role in planning, directing, reviewing and validating the project, with AI used as a development assistant for implementation and coding. I remained responsible for the project direction, scope, review of outcomes and final sign-off. The AI helped translate the agreed requirements into code, troubleshoot implementation issues and execute repeatable checks; its generated code and test results were reviewed as part of the development process.

## Project planning and technical direction · 1 December 2026

I initiated the work by asking for the project brief to be analyzed and translated into a phased implementation plan, with a clear test gate before any changes were pushed. I reviewed the proposed approach and directed the work to proceed in phases. During the initial technical assessment, the AI compared the available options against the local toolchain and revised its initial .NET recommendation to Java 21 and Spring Boot. I approved moving forward with that stack. We also adopted file-backed H2 so the application could retain records across restarts without requiring a separate database installation. I set the expectation that changes should be validated before being pushed, and the private push destination remained under confirmation.

## Intake and access control

I directed the implementation around a core requirement: users should only be able to submit and access records belonging to them. The AI assisted by implementing the owner-scoped submission and read paths. During acceptance testing, I reviewed the issue identified with stale CSRF tokens in the test client and had the write flow adjusted to obtain a fresh token for each request. The packaged API subsequently passed validation, owner-isolation and restart-persistence checks, alongside Maven verification. I also supplied the remote repository and explicitly approved publishing the source publicly while keeping application execution local-only.

## Officer workflow and decision lifecycle

I focused the workflow review on the integrity of officer actions and the correctness of claim-state transitions. The API walkthrough exposed a queue failure related to reading fields directly from a transaction proxy. I directed the issue to be investigated and corrected; the AI moved repository access behind service methods and reran the test suites against the packaged server. The resulting checks confirmed that concurrent pickups produced one successful assignment and one conflict, preventing duplicate pickup. The review also covered owner-only replies, stale commands, reserve redaction, settlement, rejection and immutable decisions. These scenarios passed.

## Team reporting and dashboard behaviour

I defined the reporting behaviour that needed to be demonstrated: team-level figures should reflect claim activity accurately, including claims with different currencies and claims that do not yet have an estimated amount. The AI implemented the database aggregates and supported the dashboard checks. The test scenario created MYR and SGD claims, included a missing SGD estimate, and then settled the MYR claim for 1,600 against a reserve of 2,000. I reviewed the expected impact: only the MYR exposure decreased, officer workload decreased, and the seven-day settled count increased. All three HTTP scenarios and Maven verification passed.

## Reliable event delivery with Kafka

I treated reliable notification delivery as an important workflow requirement: a decision should remain available to the owner even if Kafka is temporarily unavailable, and the pending event should be delivered after the broker recovers without creating duplicate notices. The AI assisted with the transactional implementation and broker-level test setup. The test stopped publication, confirmed that the owner could access the decision immediately, restarted Kafka, replayed the same event and verified that both offsets were consumed. I reviewed an initial database-inspection failure, which turned out to be caused by incorrect H2 test credentials rather than the application workflow. After the test configuration was corrected, the database contained exactly one notice. Maven verification and all HTTP scenarios passed.

## Shared Angular application and end-to-end review

I directed the integration of the claimant and officer workflows into one Angular application connected to the real API. The AI assisted with the frontend wiring and production build. I reviewed the end-to-end flow using separate browser sessions for a claimant and an officer. The walkthrough covered a newly submitted claim appearing through polling, a reserve change, an information request and reply, settlement, and delivery of the corresponding Kafka notice. I also ensured that rejection was exercised and that the officer queue was checked at a narrow screen width. The production build succeeded, and both browser sessions completed without page exceptions.

## Release preparation, repeatability and handoff

I set the release expectation that the work should be reproducible from a clean copy and that only tested changes should be pushed. I asked for a repeatable motor-claim fixture and a single command to run the checks. The AI implemented those development aids. The first clean run exposed a slow Kafka archive download, so I directed that the setup process be made more reliable; the installer was updated to try the Apache distribution mirror first and fall back to the archive. The clean rerun verified the pinned SHA-512 digest.

I reviewed the final clean-copy verification results. Maven verification, four HTTP scenarios, Kafka outage-and-replay testing, the Angular production build and the two-session Chrome walkthrough all passed. A separate rehearsal started the services using the README commands, checked both health URLs and confirmed that two fixture runs reused one open case. The dependency review reported ten moderate advisories in development tooling and zero production advisories. No public application deployment was performed.

## Timing and scope notes

Timing evidence (Kuala Lumpur, 1 December 2026): the local build began around 15:49 and the initial browser check completed around 16:04. The final handoff resumed in a later session and was checked around 23:00. These observations exclude the intervening break and are not a complete time log.

**Contribution summary:** I drove the project brief, phased delivery approach, technical direction and acceptance expectations; reviewed the workflows and test outcomes; supplied repository access and release constraints; and directed fixes when issues surfaced. The AI functioned as a coding and troubleshooting assistant, generating and modifying implementation code and helping run verification. I retain responsibility for reviewing the work and deciding whether it is ready for sign-off.
