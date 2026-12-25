# KT: policy-service so far

Read this with the code open. About 15 minutes.

## One request, end to end

Issuing a policy: `POST /api/policies/{id}/issue`

```mermaid
sequenceDiagram
    participant C as Client
    participant Ctl as PolicyController
    participant S as PolicyService
    participant R as PolicyRepository
    participant P as Policy
    participant DB as Postgres
    C->>Ctl: POST /api/policies/{id}/issue
    Ctl->>S: issue(id)
    Note over S,DB: transaction starts
    S->>R: findById(id)
    R->>DB: SELECT policy
    S->>R: nextPolicyNumber()
    R->>DB: SELECT nextval
    S->>P: issue("POL-2026-000001")
    Note over P: checks QUOTED, then sets number and status
    S->>DB: INSERT outbox_event (PolicyIssued)
    Note over S,DB: commit: the policy UPDATE and the event are saved together
    S-->>Ctl: Policy
    Ctl-->>C: PolicyResponse as JSON
```

## Who does what

| File | Its one job | It must not |
|---|---|---|
| `PolicyController` | Turn HTTP into a method call, and the result into a response | Contain business rules |
| `CreateQuoteRequest` | The shape of the input, and basic checks on it | Accept a status, id or policy number |
| `PolicyResponse` | The shape of the output | Be a database table |
| `PolicyService` | Load, act, own the transaction | Repeat the entity's rules |
| `Policy` | Protect its own state | Know about HTTP or SQL |
| `PolicyRepository` | Talk to the database | Decide anything |
| `OutboxEvent` | One message waiting to be sent, written in the same transaction as the policy | Talk to Kafka |
| `OutboxPublisher` | Send waiting messages to Kafka every 2 seconds, then mark them sent | Change policies |
| `V1` to `V4` SQL | Tables, constraints, number sequence, version column | Be edited after they have run |

## Read the code in this order

1. `Policy.java`: the constructor, then `issue()`.
2. `PolicyService.java`: note where `@Transactional` is, and that `issue()` has no `save()`.
3. `PolicyController.java`: three short methods.
4. The two DTOs in `dto/`.

## Why these choices

- **Why DTOs and not the entity?** If the API accepted a `Policy`, a client could try to send `"status": "ISSUED"`.
  If it returned one, renaming a column would break clients.
- **Why validate in the request and in the entity?** The request reports every bad field at once. The entity
  protects itself from any caller, and holds the rules that span two fields, such as expiry after inception.
- **Why 201 for create and 200 for issue?** Create makes something new, and `Location` says where it is.
  Issue changes something that already exists.
- **Why `POST /{id}/issue` and not `PUT` with a status?** Issuing is a business action with rules. A `PUT` would
  suggest the client may set the status itself.
- **Why springdoc 3.2.0?** It is the release built on Boot 4.1. Later ones target Boot 4.2.

## What the API returns (tested over HTTP, 25 Dec 2026)

| Request | Response |
|---|---|
| Create a valid quote | 201 + `Location` |
| Issue a quote, get a policy | 200 |
| Negative premium, 3 decimals, blank customer | 400, listing every bad field |
| Currency `ZZZ`, expiry before inception | 400 with the reason |
| Unknown frequency, broken JSON, malformed id | 400 |
| Unknown id | 404 |
| Issue twice, or two issues at the same moment | 409 |
| Issue a quote that has no inception date | 409 |

Before `ApiExceptionHandler` existed, an unknown id, a repeat issue, a bad currency and bad dates all returned 500.

## War story: Swagger said "No parameters"

- **Symptom:** `POST /{policyId}/issue` had no id box in Swagger, and every call returned 500.
- **Cause:** Spring matches `{policyId}` in the URL to `UUID policyId` in the method by name. Java drops
  parameter names when compiling, unless told to keep them with `-parameters`.
- **Why it hit this project:** `spring-boot-starter-parent` sets that flag. We import the BOM instead
  (decision #2), and a BOM brings versions, not compiler settings.
- **Fix:** `<parameters>true</parameters>` for the compiler plugin in the parent pom.
- **Why testing missed it:** the first test compiled the code by hand with the flag on. Test what you ship,
  built the way you ship it.
