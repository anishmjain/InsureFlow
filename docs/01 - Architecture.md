# InsureFlow — Architecture

> Version 1.0 — set 19 Dec 2026
> Mermaid blocks render on GitHub.

---

## 1. What the system does

A customer is quoted a motor policy. The policy is issued. The moment it is issued, billing must raise an invoice and split the premium into instalments. Instalments fall due, get paid, or go overdue. If an instalment stays unpaid past its grace period, the policy is a candidate for lapse.

That is the whole domain. It is small, and it is real: it is a flow that runs in production on insurance platforms.

## 2. System context

```mermaid
flowchart LR
    C["Client<br/>curl / Swagger UI"]

    subgraph PS["policy-service :8081"]
        PAPI["REST API"]
        POUT["outbox poller<br/>@Scheduled"]
    end

    subgraph BS["billing-service :8082"]
        BCON["Kafka consumer"]
        BAPI["REST API"]
        BJOB["overdue sweep<br/>@Scheduled"]
    end

    PDB[("policy_db")]
    BDB[("billing_db")]
    K{{"Kafka topic<br/>policy.events"}}

    C --> PAPI
    C --> BAPI
    PAPI --> PDB
    POUT --> PDB
    POUT -- publishes --> K
    K -- consumes --> BCON
    BCON --> BDB
    BAPI --> BDB
    BJOB --> BDB

    PS -. "never reads" .-x BDB
    BS -. "never reads" .-x PDB
```

Two services. **Two databases.** One Kafka topic. The crossed-out arrows are the rule that makes this architecture rather than a monolith in two folders: neither service can reach the other's data. If billing needs to know something about a policy, the event carried it or billing does not get it.

## 3. The two hard problems

Everything else in this project is scaffolding around these two.

### Problem 1 — the dual write

`policy-service` has to do two things when a policy is issued: save the policy row, and publish `PolicyIssued`. Those are two different systems. There is no transaction that spans both.

```mermaid
sequenceDiagram
    participant API as policy-service
    participant DB as policy_db
    participant K as Kafka

    Note over API,K: The naive version, and why it is broken
    API->>DB: save policy (committed)
    API--xK: publish PolicyIssued
    Note right of API: process dies here
    Note over DB,K: Policy exists. No invoice will ever be raised.<br/>The customer is insured and never billed.
```

Reverse the order and it fails the other way: the event is published, the save rolls back, and billing invoices a policy that does not exist.

**Solution: the transactional outbox.** The event is written to an `outbox_event` table *in the same database transaction as the policy*. Either both land or neither does. A separate scheduled poller reads unpublished rows and puts them on Kafka, marking them published afterwards.

```mermaid
sequenceDiagram
    participant API as policy-service API
    participant DB as policy_db
    participant P as outbox poller
    participant K as Kafka

    rect rgb(235, 243, 255)
        Note over API,DB: one transaction
        API->>DB: INSERT policy (status ISSUED)
        API->>DB: INSERT outbox_event (PolicyIssued)
    end
    API-->>API: commit

    loop every 2s
        P->>DB: SELECT where published_at IS NULL
        P->>K: publish
        P->>DB: UPDATE published_at
    end
```

The poller can crash after publishing and before marking the row. It will then publish the same event again. That is deliberate: the outbox gives **at-least-once** delivery, and the consumer is what makes it safe.

### Problem 2 — at-least-once delivery

Kafka redelivers. A rebalance, a consumer restart, an un-acked message, or the outbox poller above will all cause `billing-service` to see the same `PolicyIssued` twice. Done naively, that is two invoices for one policy — a customer billed twice. In insurance that is not a bug, it is a regulatory incident.

**Solution: the idempotent consumer.** A `processed_event` table with `event_id` as the primary key. The consumer inserts the event id *first*, in the same transaction that creates the invoice. A duplicate hits the primary key, the transaction aborts, nothing is written twice.

```mermaid
flowchart TD
    A["event arrives"] --> B{"INSERT event_id<br/>into processed_event"}
    B -- "duplicate key" --> C["already handled<br/>ack and drop"]
    B -- "inserted" --> D["create invoice + instalments"]
    D --> E["commit"]
    E --> F["ack offset"]
    D -- "any failure" --> G["rollback everything<br/>including the event_id"]
    G --> H["no ack → Kafka redelivers"]
```

Two guarantees, deliberately overlapping:
1. `processed_event.event_id` as primary key — catches a replayed *event*.
2. A unique constraint on `invoice.policy_number` — catches a second invoice arriving by any other route, including a bug.

Belt and braces. The database is the last line and the only one that cannot be bypassed.

## 4. Domain model

### policy-service — `policy_db`

```mermaid
erDiagram
    POLICY {
        uuid policy_id PK
        varchar policy_number UK
        varchar customer_id
        varchar product_code
        varchar status
        date inception_date
        date expiry_date
        numeric premium_amount
        char premium_currency
        varchar payment_frequency
        timestamptz created_at
        timestamptz updated_at
    }
    OUTBOX_EVENT {
        uuid event_id PK
        varchar aggregate_type
        varchar aggregate_id
        varchar event_type
        jsonb payload
        timestamptz created_at
        timestamptz published_at
    }
```

Policy status is a guarded state machine, not a string anyone can set:

```mermaid
stateDiagram-v2
    [*] --> QUOTED
    QUOTED --> ISSUED : issue()
    QUOTED --> EXPIRED : quote validity passes
    ISSUED --> LAPSED : lapse() after grace
    QUOTED --> CANCELLED : cancel()
    ISSUED --> CANCELLED : cancel()
    LAPSED --> ISSUED : reinstate()
    CANCELLED --> [*]
    EXPIRED --> [*]
```

Illegal transitions throw. `CANCELLED -> ISSUED` does not exist, and the code must say so rather than relying on nobody trying it.

### billing-service — `billing_db`

```mermaid
erDiagram
    INVOICE ||--|{ INSTALMENT : "splits into"
    INSTALMENT ||--o| PAYMENT : "receives"

    INVOICE {
        uuid invoice_id PK
        varchar policy_number UK
        numeric total_amount
        char currency
        varchar status
        timestamptz issued_at
    }
    INSTALMENT {
        uuid instalment_id PK
        uuid invoice_id FK
        int sequence_no
        date due_date
        numeric amount
        varchar status
        timestamptz paid_at
    }
    PAYMENT {
        uuid payment_id PK
        uuid instalment_id FK
        numeric amount
        varchar reference UK
        timestamptz paid_at
    }
    PROCESSED_EVENT {
        uuid event_id PK
        varchar event_type
        timestamptz consumed_at
    }
```

`PROCESSED_EVENT` stands alone on purpose: it has no foreign keys and belongs to no aggregate. It is infrastructure, and it is the most important table in the project.

## 5. The event contract

One topic, `policy.events`, keyed by `policy_number` so all events for a policy land on the same partition and keep their order.

```json
{
  "eventId": "9f1c2a8e-4b11-4a6d-9a0e-7f2c5d1b3e44",
  "eventType": "PolicyIssued",
  "eventVersion": 1,
  "occurredAt": "2026-12-20T18:30:00Z",
  "aggregateId": "POL-2026-000123",
  "payload": {
    "policyNumber": "POL-2026-000123",
    "customerId": "CUS-0001",
    "productCode": "MOTOR_COMP",
    "inceptionDate": "2027-01-01",
    "premiumAmount": "12000.00",
    "premiumCurrency": "INR",
    "paymentFrequency": "MONTHLY"
  }
}
```

Contract rules:

- **`eventId` is the idempotency key.** Generated by the producer when the outbox row is written, never by the consumer.
- **Amounts are JSON strings.** `12000.00` as a JSON number is a float on the other side of the wire. Money never travels as a float.
- **Past tense, always.** `PolicyIssued`, not `IssuePolicy`. An event is a fact that already happened; a command is a request that may be refused.
- **`eventVersion` is present from day one,** even at 1. Adding it later means a consumer that cannot tell old from new.
- **The payload is self-contained.** Billing never calls policy-service back. If billing needs a field, it goes in the contract.

## 6. The dunning flow

```mermaid
stateDiagram-v2
    [*] --> DUE : invoice raised
    DUE --> PAID : payment received
    DUE --> OVERDUE : due date passes unpaid
    OVERDUE --> PAID : late payment received
    OVERDUE --> LAPSE_CANDIDATE : grace period expires
    LAPSE_CANDIDATE --> PAID : payment inside reinstatement window
    PAID --> [*]
```

Instalment-level rules for v1:

| Day, relative to due date | What happens |
|---|---|
| 0 | Instalment falls `DUE` |
| +1 | Overdue sweep marks it `OVERDUE` |
| +3 | First reminder (logged, not emailed — email is out of scope) |
| +10 | Second reminder |
| +15 | Grace expires, instalment becomes `LAPSE_CANDIDATE` |

In v1 the lapse decision is computed and exposed; it does **not** travel back to policy-service as an event. That round trip is the first item on the 40-hour list.

Invoice status is derived from its instalments, never set directly: `OPEN` while any instalment is unpaid, `CLOSED` once all are paid.

## 7. Money arithmetic

An annual premium of 12,000.00 split monthly is 1,000.00 twelve times. 10,000.00 split monthly is 833.333... — and the remainder has to go somewhere.

Rule: divide with scale 2, rounding **down**, then put the remainder on the **first** instalment. The sum of the instalments must equal the invoice total, exactly, always. That invariant gets a unit test, and that test is the cheapest credibility in the repo.

## 8. The break-test list

A concept is not learned until it has been broken. Run the test, read the actual error, write one line in the learning log.

| # | Break this | What should happen | Concept it teaches |
|---|---|---|---|
| 1 | Remove `@Transactional` from the issue-policy method, kill the process between the two inserts | Policy exists, outbox row does not. No invoice, ever. | Why the outbox needs the same transaction |
| 2 | Publish the same `PolicyIssued` twice, with idempotency removed | Two invoices, one policy. Customer double-billed. | At-least-once delivery |
| 3 | Put idempotency back, publish twice again | One invoice. Second attempt dies on the primary key. | Idempotent consumer |
| 4 | Stop billing-service, issue three policies, restart it | All three events arrive on restart | Consumer offsets and durability |
| 5 | Change `premium_amount` to `double`, split 0.10 + 0.20 | `0.30000000000000004` | Why money is `BigDecimal` |
| 6 | Drop the primary key on `processed_event`, replay under two consumer threads | Race, duplicate invoices | Why the constraint lives in the database, not the code |
| 7 | Stop Postgres, leave Kafka running, send an event | Consumer cannot commit, does not ack, retries forever | Why a dead-letter topic is needed |
| 8 | Remove `@Service` from a service class | `NoSuchBeanDefinitionException`, read it fully | Component scanning |
| 9 | Make billing-service query `policy_db` directly | It works — and that is the point | Why nothing but discipline enforces service boundaries |
| 10 | Set the Kafka key to `null` and publish events out of order | Events for one policy land on different partitions, order lost | Partitioning and ordering guarantees |

Tests 1, 2, 3 and 5 are mandatory.

## 9. What this is not

- Not a frontend. The client is Swagger UI and `curl`.
- Not deployed. Local Docker Compose only.
- Not authenticated. FlowState already proves JWT and Spring Security.
- Not multi-tenant, not internationalised, not audited beyond `created_at` and `updated_at`.
- Not a commission engine. One topic, one producer, one consumer.

Every one of those is a deliberate cut, and "I cut it deliberately, here is what it would have cost" is a stronger answer than having built it badly.
