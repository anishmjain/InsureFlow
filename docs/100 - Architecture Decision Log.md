# InsureFlow - Architecture Decision Log

Every entry names the alternative that lost. A note without an alternative is a
note, not a decision, and does not belong here.

---

## Decision #1 - One mono-repo, two Maven modules

**Chosen:** a single repository `InsureFlow` with `policy-service` and
`billing-service` as Maven modules under one parent pom.

**Rejected:** two separate repositories, one per service.

**Why:** one README, one `docker-compose.yml`, one CI workflow, one link to
share. Separate repos are what a real organisation does because teams
deploy independently; at two services and one developer that buys nothing and
doubles the setup. The service boundary is enforced by separate databases and
separate Spring contexts, not by repository walls.

---

## Decision #2 - Import `spring-boot-dependencies` as a BOM, do not inherit `spring-boot-starter-parent`

**Chosen:** our own parent pom, with `spring-boot-dependencies` imported into
`dependencyManagement` and the Boot version held in a single `<spring-boot.version>`
property.

**Rejected:** `spring-boot-starter-parent` as the Maven parent, which is what
Spring Initializr generates.

**Why:** in a multi-module build the parent slot is better used by our own
aggregator. Changing the Boot version becomes a one-line property edit rather
than a parent swap, which matters because decision #3 may still be reversed.

**Cost accepted:** the compiler release, the `-parameters` flag and `spring-boot-maven-plugin` must be
declared explicitly instead of inherited. Both are done in the parent pom.

---

## Decision #3 - Spring Boot 4.1 on Java 21

**Chosen:** Spring Boot 4.1.3, Java 21.

**Rejected:** Spring Boot 3.5 on Java 17, which is what FlowState uses.

**Why:** Boot 3.5 left open-source support on 30 June 2026 and Boot 4.0's
support ends 31 December 2026, so 4.1 is the current line with headroom. FlowState
already demonstrates Boot 3, so Boot 4 adds something rather than repeating.
Java 21 is the LTS the Spring team recommends.

**Cost accepted:** Boot 4 moved to Spring Framework 7, Jakarta EE 11 and
Jackson 3, and split the starters. `spring-boot-starter-web` is deprecated in
favour of `spring-boot-starter-webmvc`; Kafka and Flyway now have first-party
starters (`spring-boot-starter-kafka`, `spring-boot-starter-flyway`) where Boot 3
required `spring-kafka` and `flyway-core` directly. Articles and answers found
online will mostly be for 3.x and some will not compile.

**Reversal condition, agreed in advance:** if more than one hour is lost to a
wall specific to Boot 4, drop `<spring-boot.version>` to `3.5.16`, swap
`spring-boot-starter-webmvc` back to `spring-boot-starter-web`, replace the
Kafka and Flyway starters with their direct dependencies, and record the
reversal here as decision #3a with the reason. A documented reversal is a better
record than a version number.

---

## Decision #4 - Database per service, inside one Postgres container

**Chosen:** `policy_db` and `billing_db`, created by an init script in a single
`postgres:17-alpine` container.

**Rejected:** one shared database with two schemas; or two Postgres containers.

**Why:** the isolation that matters is that neither service can read the other's
tables, and separate databases give that. Two containers would give the same
isolation and cost a second Postgres on a laptop for nothing. A shared database
is what makes most "microservices" projects monoliths wearing a hat.

**Known weakness:** both services currently connect with the same credentials,
so the boundary is discipline rather than enforcement. Separate database users
are a one-line change if it ever matters; noted rather than hidden.

---

## Decision #5 - Two advertised Kafka listeners

**Chosen:** the broker advertises `kafka:9092` to other containers and
`localhost:29092` to the host.

**Rejected:** a single listener.

**Why:** the services are meant to be run from IntelliJ with the debugger
attached while Kafka runs in Docker. With one listener, a client either resolves
the broker from inside the Docker network or from the host, never both.

**Why it matters beyond convenience:** a mismatch here does not fail loudly. The
broker accepts the TCP connection, then returns metadata pointing at a hostname
the client cannot resolve, and the client hangs. It is the most common Kafka-in-
Docker failure and it looks like a code bug.

---

## Decision #6 - `docker compose up` starts infrastructure only

**Chosen:** `postgres` and `kafka` start by default; the services are behind the
`apps` profile.

**Rejected:** everything starting by default.

**Why:** the daily loop is "infrastructure in Docker, services in the IDE". A
default that rebuilds two Java images on every `up` punishes the common case.
`docker compose --profile apps up --build` remains the one-command path for a
reviewer from a clean clone, which is what the README promises.

---

## Decision #7 - Flyway owns the schema, and starts disabled

**Chosen:** `spring.jpa.hibernate.ddl-auto=validate` with Flyway owning every
schema change. `spring.flyway.enabled` is `false` until the first migration
exists in Phase 1.

**Rejected:** `ddl-auto=update`, which is what most tutorial projects ship.

**Why:** the premise of this project is production practice, and generated
schema is the most visible contradiction of it. `validate` means Hibernate
checks the entities against what Flyway built and refuses to start on a
mismatch, which turns a silent drift into a startup failure.

---

## Decision #8 - No Kafka dependency in Phase 0

**Chosen:** the Kafka broker runs from Phase 0, but neither service declares a
Kafka dependency until Phase 2.

**Rejected:** wiring the producer and consumer into the skeleton up front.

**Why:** adding the dependency and watching what it pulls in is part of learning
what Kafka brings. A skeleton that already works teaches nothing.

---

## Decision #9 - Timestamps set by JPA callbacks

**Chosen:** `@PrePersist` and `@PreUpdate` methods on `Policy` set `created_at`
and `updated_at`.

**Rejected:** Hibernate's `@CreationTimestamp` / `@UpdateTimestamp`; a database
trigger.

**Why:** the callbacks are standard JPA and visible in the entity. The column
default does not help, because Hibernate inserts an explicit NULL.

**Cost accepted:** bulk JPQL updates and raw SQL bypass the callbacks. Only a
trigger would catch those.

---

## Decision #10 - A quote can be cancelled as well as an issued policy

**Chosen:** `cancel()` is legal from `QUOTED` and `ISSUED`.

**Rejected:** `ISSUED` only, which was considered first the same day.

**Why:** cancelling a quote is possible, just rarely useful. It has no
financial effect, so allowing it is harmless and the code stays as written.

**Cost accepted:** `CANCELLED` alone does not say whether cover ever existed. A
missing `policy_number` does: only `issue()` sets one.

---

## Decision #11 - Policy numbers come from a database sequence

**Chosen:** `policy_number_seq`, formatted as `POL-<year>-<six digits>`.

**Rejected:** row count plus one; a lock around the count.

**Why:** counting gives two simultaneous requests the same number. A lock fixes
that by making every request queue. A sequence needs neither.

**Cost accepted:** gaps after a rollback or a refused issue, and no yearly restart.

---

## Decision #12 - Optimistic locking on `Policy`

**Chosen:** a `@Version` column. The losing request gets a 409.

**Rejected:** locking the row while it is read (`SELECT ... FOR UPDATE`).

**Why:** two people issuing one policy at once is rare, so making every request
wait is the wrong trade. Without either, both succeed and one policy sends two
events to billing.

**Cost accepted:** the loser has to fetch the policy again and retry.

---

## Decision #13 - The outbox stores the whole message

**Chosen:** `outbox_event.payload` holds the exact JSON that goes to Kafka.

**Rejected:** storing only the policy id and building the message when sending.

**Why:** an event records what was true when it happened. If the policy changed
before sending, a message built later would describe the wrong moment.

**Cost accepted:** some values are stored twice, and sent rows need clearing out
eventually.

---

## Decision #14 - Poll the outbox, send in order, mark after the confirmation

**Chosen:** a scheduled job reads unsent rows every 2 seconds, sends them one at a
time, waits for Kafka to confirm each, then marks it. It stops at the first failure.

**Rejected:** reading the database log with Debezium; marking before sending;
skipping a failed message and carrying on.

**Why:** Debezium is another system to run for one table. Marking first can lose a
message. Skipping lets later messages overtake the failed one.

**Cost accepted:** up to 2 seconds of delay, duplicates after a crash, and a message
that can never be sent blocks the ones behind it.

---

## Decision #15 - Billing identifies a policy by its number

**Chosen:** `invoice.policy_number` is unique. Billing never stores the policy's id.

**Rejected:** a unique `policy_id`, as first planned. The event does not carry the
id, so it would have to be added to the contract and to messages already sent.

**Why:** the number is already in every event, is unique, and is what a customer or
a support agent would quote.

**Cost accepted:** a policy number can never be changed once it is issued.

---

## Decision #16 - Round instalments down, put the remainder on the first

**Chosen:** 10,000.00 over 12 months is 833.37, then eleven payments of 833.33.

**Rejected:** rounding `HALF_UP`, as first planned; putting the remainder on the last.

**Why:** rounding up can bill too much, so the odd instalment would have to be
smaller. Rounding down always leaves a remainder of zero or more. Collecting it
first means it is not lost if the policy lapses early.

---

## Decision #17 - A policy cannot be issued without an inception date

**Chosen:** `issue()` refuses with a 409. A quote may still leave the date out.

**Rejected:** letting billing deal with a missing date.

**Why:** billing counts due dates from it. Billing could only fail on the event,
long after the client was told the policy was issued.

**Cost accepted:** a quote cannot be edited, so the client has to create a new one
with a date.

---

## Decision #18 - Retry a failed message until it works

**Chosen:** billing retries every 5 seconds without giving up.

**Rejected:** the Spring Kafka default, which skips a message after 10 quick tries;
a dead-letter topic.

**Why:** a skipped `PolicyIssued` is a customer who is never billed, and nobody is
told. A blocked partition is loud and loses nothing. A dead-letter topic is the
better answer in production, but it needs someone watching it.

**Cost accepted:** one message that can never succeed holds up the others in its
partition until it is dealt with by hand.

---

## Decision #19 - An invoice is OPEN or CLOSED, and an instalment is paid in full

**Chosen:** `OPEN` while any instalment is unpaid, `CLOSED` once all are paid. A
payment must match the instalment's amount exactly.

**Rejected:** a `PARTIALLY_PAID` status; accepting part of an instalment.

**Why:** the instalments already show how much is paid, so a third status only
repeats it. Part payments need a running balance and rules for what is left over.

**Cost accepted:** a customer who can pay only part of an instalment is refused.
Allowing it later means dropping the one-payment-per-instalment constraint.

---

## Decision #20 - The client sends a reference with every payment

**Chosen:** the same reference again returns the original payment with a 200. A new
reference for a paid instalment gets a 409, and so does a used reference sent for a
different instalment or amount.

**Rejected:** spotting repeats by amount and time; answering a retry with an error.

**Why:** two real payments can look identical. A retry usually means the first reply
was lost, so an error would tell a customer who has paid that they have not.

**Cost accepted:** it relies on the client keeping the reference when it retries.
