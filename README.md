# InsureFlow

Event-driven insurance policy issuance and instalment billing, built with
Spring Boot 4 and Apache Kafka.

> **Status: Phase 3 of 6 - policy to invoice, end to end.**
> `policy-service` creates a quote and issues it as a policy. Try it in Swagger at
> http://localhost:8081/swagger-ui.html. Issuing publishes a `PolicyIssued` event
> through a transactional outbox. `billing-service` consumes it and raises one
> invoice, split into instalments, however many times the event arrives. There are
> no payments, overdue handling or automated tests yet. This README describes
> only what exists; it grows as phases land. See
> `docs/100 - Architecture Decision Log.md` for why things are the way they are.

---

## What it will do

A policy is quoted, then issued. On issue, `policy-service` publishes a
`PolicyIssued` event. `billing-service` consumes it, raises an invoice, and
splits the premium into instalments. Instalments fall due, get paid, or go
overdue and enter dunning.

The two problems the project exists to solve:

1. **The dual write.** `policy-service` has to save a policy *and* publish an
   event, which are two systems and cannot share a transaction. Solved with a
   transactional outbox.
2. **At-least-once delivery.** Kafka redelivers, so `billing-service` can see the
   same event twice and must not raise two invoices. Solved with an idempotent
   consumer keyed on event identity, backed by a database constraint.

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

That starts Postgres (with `policy_db` and `billing_db` created) and a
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

### Stopping

```bash
docker compose down          # keeps the data volumes
docker compose down -v       # wipes Postgres and Kafka data
```

---

## Layout

```
InsureFlow
├── pom.xml                    parent: Boot version, BOM import, module list
├── docker-compose.yml         Postgres + Kafka; services behind the "apps" profile
├── .run/                      committed IntelliJ run configurations
├── infra/postgres/            init script that creates the two databases
├── docs/                      architecture, code walkthrough, decision log
├── policy-service/            owns the policy aggregate, publishes PolicyIssued
└── billing-service/           consumes PolicyIssued, owns invoices and dunning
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
| Containers | Docker Compose |

---

## Phase status

| Phase | Scope | State |
|---:|---|---|
| 0 | Repo, compose, both services boot | **done** |
| 1 | policy-service: quote, issue, read | **done** |
| 2 | Transactional outbox and Kafka producer | **done** |
| 3 | billing-service consumer, invoicing, idempotency | **done** |
| 4 | Payments and the overdue sweep | next |
| 5 | Tests and CI | |
| 6 | Full documentation | |

---

## Author

**Anish Manish Jain** - built to model, end to end, the policy-to-billing flow
behind a production dunning defect fixed on a live insurance platform.
