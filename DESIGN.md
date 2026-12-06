# Design notes

## What a balance means

The reporting measure is period net cash flow in USD. A contribution of $100 and a distribution of $30 yield credits of $100, debits of $30, and net cash flow of $70. Valuation or investment performance would also require holdings, prices, timing conventions, and an agreed return methodology. One currency keeps investor totals across funds additive.

The investor view uses the same direction as the fund view. For example, a distribution contributes to the debit column on both reports. A cash-flow statement from the investor's personal perspective would need its own contract.

The first posting between an investor and a fund establishes activity between them. The transaction carries the full attribution. The model can represent any number of investors per fund and funds per investor. Unfunded commitments or ownership percentages would require a separate membership record.

## Storage and boundaries

The application is one Spring Boot process. Spring MVC owns the wire contract and validation. The ledger service owns posting and correction transactions. Spring JDBC makes client predicates, lock conditions, and report aggregation visible. Flyway owns the schema. H2 gives each reviewer a real SQL database on first boot.

```mermaid
erDiagram
    CLIENT_ACCOUNT ||--o{ FUND : owns
    CLIENT_ACCOUNT ||--o{ INVESTOR : owns
    CLIENT_ACCOUNT ||--o{ LEDGER_ENTRY : records
    LEDGER_ENTRY ||--|{ LEDGER_REVISION : has
    FUND ||--o{ LEDGER_REVISION : receives
    INVESTOR ||--o{ LEDGER_REVISION : participates_in
```

| Record | Role | Integrity rule |
| --- | --- | --- |
| `client_account` | SaaS client and key lookup | Registration issues a random key once. A unique digest supports lookup. |
| `fund`, `investor` | Client-owned directories | Composite primary key `(client_id, id)` and a version for conditional edits. |
| `ledger_entry` | Stable posting identity | Unique `(client_id, external_reference)` and a pointer to the current revision. |
| `ledger_revision` | Amount, type, effective date, parties, and void status at each revision | Composite foreign keys protect all three references. Every edit appends a row. |

Registration assigns a client ID and a generated 32-byte credential. The API key resolves the client server-side. Queries bind that client on every read and write. Cross-client IDs fail even when supplied in a valid request by an authenticated caller. Composite foreign keys enforce the same relationship if application validation changes.

## Three decisions worth reviewing

**Retries.** A unique client/reference pair arbitrates competing POST requests. The winner writes the identity and first revision in one transaction. A losing request rolls back, reads the original revision, and compares the substantive fields. Matching data returns the original receipt. A mismatch returns a conflict. A replay following a correction or void still acknowledges the original posting. GET returns current state. A reference from a rejected first write remains available for retry.

**Corrections.** PUT and DELETE compare the supplied version with the current pointer. The SQL update checks the version again so two simultaneous writers cannot both win. The pointer change and new revision commit together. A failed foreign key check rolls back both. DELETE appends a void revision. Directory records used in any historical revision remain available for audit.

**Reports.** SQL joins each posting to its current, active revision, filters by client, subject, and inclusive transaction date, and aggregates by type. The Java enum supplies the sign for each of the five types in one place. The database sums exact decimal values and Java computes totals with `BigDecimal`. Transaction writes cost one extra revision insert and reports return at most five aggregate rows from the database. An amendment can restate an earlier period. Reproducing a report exactly as it appeared on a past publication date would need an additional recorded-time cutoff or a published report snapshot.

## Verification

| Question | Reproducible check |
| --- | --- |
| Do reports reconcile across clients, funds, investors, and dates? | `ReportHttpTest` checks the many-to-many example, month boundaries, negative and zero totals, and sums above a single posting's numeric limit. `TransactionHttpTest` checks tenant isolation. |
| Can retries or simultaneous edits distort cash flow? | `ConcurrentPostingHttpTest` races independent HTTP requests and verifies the winning revision and reported amount. |
| Does a bad correction leave a partial update? | `TransactionHttpTest` exercises rollback, preserved receipts, void history, and protected directory deletion. |
| Can a reviewer exercise the contract? | `ClientHttpTest` checks onboarding and key isolation. `DirectoryHttpTest` covers CRUD, authentication, version errors, pagination bounds, health, and OpenAPI routes. `examples/demo.py` reconciles two live reports. |

## Operating beyond the local demo

For a shared deployment, the first changes would be an identity provider with tenant and actor claims, role enforcement, managed secrets, and durable SQL storage with backup and restore tests. The demo authenticates the client only. Production audit requirements usually also need the individual actor, a correction reason, access controls on history, and a retention policy.

MySQL is a reasonable target. Migrating would require its UUID and timestamp representations, MySQL-specific Flyway validation, and rerunning the concurrency and precision suite against InnoDB. The current build exercises H2. For larger ledgers, use representative data and execution plans to evaluate the client/fund/date and client/investor/date indexes. Stable cursor pagination, incremental summaries, or report snapshots would address different measured bottlenecks.

OpenAI Codex assisted with implementation, testing, and documentation. The repository includes the repeatable checks used to verify the business rules.
