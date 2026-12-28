# InsureFlow

[![CI](https://github.com/anishmjain/InsureFlow/actions/workflows/ci.yml/badge.svg)](https://github.com/anishmjain/InsureFlow/actions/workflows/ci.yml)

Event-driven insurance policy issuance and instalment billing, built with
Spring Boot 4 and Apache Kafka.

> **Status:** policy to invoice works end to end, with automated tests.
> Instalments can be paid, and unpaid ones are marked overdue every night. Reminders,
> lapse and part payments are **not built**. This README describes only what exists,
> and says so where something does not.

---

## What it does

1. `policy-service` creates a quote and issues it as a policy.
2. Issuing publishes a `PolicyIssued` event to Kafka.
3. `billing-service` reads the event and raises one invoice, split into monthly,
   quarterly or annual instalments that add up to the premium exactly.
4. Every night at 1 a.m. India time, `billing-service` marks unpaid instalments past
   their due date as overdue. A missed night is caught by the next run.
5. A payment settles one whole instalment. The invoice closes with the last one. A
   retry with the same reference returns the first payment instead of paying twice.

The two problems the project exists to solve:

1. **The dual write.** `policy-service` has to save a policy *and* publish an
   event, which are two systems and cannot share a transaction. Solved with a
   transactional outbox.
2. **At-least-once delivery.** Kafka redelivers, so `billing-service` can see the
   same event twice and must not raise two invoices. Solved with an idempotent
   consumer keyed on event identity, backed by a database constraint.

The reasoning behind each choice, and what was rejected, is in the
[decision log](docs/100%20-%20Architecture%20Decision%20Log.md). The design is in
[Architecture](docs/01%20-%20Architecture.md), which also covers the planned dunning flow.

---

## Running it

### Prerequisites

- JDK 21
- Docker and Docker Compose
- Maven 3.9+ (or the IntelliJ bundled Maven)

### Day-to-day: infrastructure in Docker, services in the IDE

```bash
cp .env.example .env
docker compose up -d
```

That starts Postgres (with `policy_db`, `billing_db` and `billing_test` created) and a
single-node Kafka broker. Then run `policy-service` and `billing-service` from
IntelliJ - both run configurations are committed in `.run/` and appear in the
run dropdown as soon as the project is imported.

Check both are alive:

```bash
curl http://localhost:8081/actuator/health
curl http://localhost:8082/actuator/health
```

Both should return `{"status":"UP", ...}` with database details.

> **On Windows PowerShell**, `curl` is an alias for `Invoke-WebRequest`, which is
> not curl and reports connection problems differently. Use `curl.exe`, which
> ships with Windows 10 and later:
>
> ```powershell
> Copy-Item .env.example .env
> docker compose up -d
> curl.exe http://localhost:8081/actuator/health
> curl.exe http://localhost:8082/actuator/health
> ```
>
> Or use PowerShell natively, which pretty-prints the JSON:
>
> ```powershell
> Invoke-RestMethod http://localhost:8081/actuator/health | ConvertTo-Json -Depth 5
> ```

### One command, from a clean clone

```bash
docker compose --profile apps up --build
```

Builds both service images and starts the whole stack. Slower, and it is the
path a reviewer takes rather than the one used while developing.

### Try it

Open Swagger at http://localhost:8081/swagger-ui.html, create a quote, then issue it
with the `policyId` from the response. To see the invoice that billing raised:

```bash
docker exec insureflow-postgres psql -U insureflow -d billing_db -c "SELECT policy_number, sequence_no, due_date, amount FROM invoice JOIN instalment USING (invoice_id) ORDER BY 1, 2"
```

To pay the first instalment, use billing's Swagger at
http://localhost:8082/swagger-ui.html with the policy number, the exact amount and any
new `reference`. Send the same request twice to see that it is only paid once.

### Stopping

```bash
docker compose down          # keeps the data volumes
docker compose down -v       # wipes Postgres and Kafka data
```

---

## Tests

```bash
docker compose up -d
mvn verify
```

| Test | What it proves |
|---|---|
| `PolicyTest` | A policy cannot be issued twice, or have a negative premium |
| `InstalmentSplitterTest` | Instalments always add up to the premium, to the last paisa |
| `RepeatedEventTest` | The same event delivered twice bills the customer once. Runs on real Postgres, in its own database, because two of the three guards are database constraints |
| `OverdueServiceTest` | An instalment is overdue from the day after its due date, and a payment made while the sweep runs is not overwritten |
| `PaymentServiceTest` | A payment sent twice is taken once, even at the same moment, and the invoice closes with the last payment |

On every push, [CI](.github/workflows/ci.yml) runs these. It also starts the whole
system in Docker, issues a policy and waits for its invoice
([smoke-test.sh](infra/smoke-test.sh)).

> If your Postgres volume is older than the `billing_test` database, create it once:
> `docker exec insureflow-postgres psql -U insureflow -d postgres -c "CREATE DATABASE billing_test"`

---

## Layout

```
InsureFlow
├── pom.xml                    parent: Boot version, BOM import, module list
├── docker-compose.yml         Postgres + Kafka; services behind the "apps" profile
├── .github/workflows/         CI: tests, then the whole system in Docker
├── .run/                      committed IntelliJ run configurations
├── infra/                     database init script and the smoke test
├── docs/                      architecture, code walkthrough, decision log
├── policy-service/            owns the policy aggregate, publishes PolicyIssued
└── billing-service/           consumes PolicyIssued, invoices, payments, late instalments
```

### Ports

| Service | Port | Notes |
|---|---|---|
| policy-service | 8081 | |
| billing-service | 8082 | |
| Postgres | 5432 | user and password `insureflow` by default |
| Kafka | 29092 | from the host; containers use `kafka:9092` |

---

## Tech stack

| Category | Choice |
|---|---|
| Language | Java 21 |
| Framework | Spring Boot 4.1 |
| Messaging | Apache Kafka (KRaft, single broker) |
| Persistence | Spring Data JPA, Hibernate, PostgreSQL 17 |
| Migrations | Flyway |
| Build | Maven, multi-module |
| Tests | JUnit, AssertJ, Spring Boot Test |
| Containers and CI | Docker Compose, GitHub Actions |

---

## Phase status

| Phase | Scope | State |
|---:|---|---|
| 0 | Repo, compose, both services boot | **done** |
| 1 | policy-service: quote, issue, read | **done** |
| 2 | Transactional outbox and Kafka producer | **done** |
| 3 | billing-service consumer, invoicing, idempotency | **done** |
| 5 | Tests and CI | **done** |
| 4 | Payments and the overdue sweep | **done** |
| 6 | Full documentation | |

---

## Author

**Anish Manish Jain** - built to model, end to end, the policy-to-billing flow
behind a production dunning defect fixed on a live insurance platform.
