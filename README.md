# Fund Ledger API

A Java 21 and Spring Boot service for recording a client's fund transactions and reconciling cash activity by fund or investor. Each posting identifies one fund, one investor, one effective date, and a positive USD amount.

## Run

To run the review ZIP, extract it, open the project folder, and use Java 21 with the bundled executable.

```sh
java -jar dist/fund-ledger-api.jar
```

To run from source, install JDK 21 and run this command from the project root. The first build downloads Maven and its dependencies.

```sh
./mvnw spring-boot:run
```

On Windows PowerShell, run `.\mvnw.cmd spring-boot:run` from the same folder. IntelliJ IDEA can also open `pom.xml` as a Maven project with project SDK 21.

Open the interactive API, select **Authorize**, and enter `demo-alpha`. A second example client uses `demo-beta`. Both start with empty directories. The service binds to loopback and the default H2 database lasts for the life of the process. [Swagger UI](http://127.0.0.1:8080/docs) · [OpenAPI JSON](http://127.0.0.1:8080/v3/api-docs) · [Health](http://127.0.0.1:8080/actuator/health)

## Reconcile an example

With the application running, execute the following from a second terminal. The script uses the Python 3 standard library and creates fresh example records on each run.

```sh
python3 examples/demo.py
```

Two funds and two investors share seven postings. The script retries one contribution and verifies that the same receipt comes back. It then checks these January totals against the live API.

| January report | Transactions | Credits | Debits | Net cash flow |
| --- | ---: | ---: | ---: | ---: |
| Cedar Fund, across investors | 5 | $1,000.30 | $115.05 | $885.25 |
| Alex Trust, across funds | 4 | $1,020.10 | $110.00 | $910.10 |

The fund report includes Jo Partners' activity at Cedar. Alex Trust's report includes a $20.00 contribution to Lake Fund. A $500.00 February contribution falls outside both reports.

## API contract

Use the prefix `/api/v1`. Register a client with `POST /clients` and a name to receive an API key once, or use a demo key. Send that value in `X-API-Key` on subsequent calls. The key selects the client. Fund and investor IDs come from the creation response.

| Resource | Operations | Behavior |
| --- | --- | --- |
| `/clients`, `/clients/me` | POST registration, GET profile | Register with a name. The profile returns the authenticated client ID and name. |
| `/funds`, `/investors` | POST, GET | Create with `{"name":"Cedar Fund"}`. List in name and ID order. |
| `/funds/{id}`, `/investors/{id}` | GET, PUT, DELETE | Retrieve, rename, or delete an unreferenced resource. |
| `/transactions` | POST, GET | Post or replay a receipt. List active entries by `fundId`, `investorId`, `from`, or `to`, newest date first. |
| `/transactions/{id}` | GET, PUT, DELETE | Retrieve, replace with a corrected revision, or void. |
| `/transactions/{id}/history` | GET | Read all revisions, including voids, in version order. |
| `/funds/{id}/report`, `/investors/{id}/report` | GET | Request totals and a five-type breakdown. Optional `from` and `to` are inclusive ISO dates. |

**Example transaction body**

```json
{
  "externalReference": "subscription-001",
  "fundId": "de000000-0000-4000-8000-000000000001",
  "investorId": "de000000-0000-4000-8000-000000000002",
  "transactionDate": "2026-01-15",
  "type": "CONTRIBUTION",
  "amount": "1000.10"
}
```

Replace the two example IDs with IDs returned by your own create calls. Use the same complete body shape for a correction and retain the original external reference.

| Fund credits | Fund debits |
| --- | --- |
| `CONTRIBUTION`, `INTEREST_INCOME` | `DISTRIBUTION`, `GENERAL_EXPENSE`, `MANAGEMENT_FEE` |

- Monetary responses use decimal strings with two fractional digits. Each posting allows up to 16 integer digits and two fractional digits. Extra precision receives a validation error.
- Each report returns positive credit and debit totals and a signed `netCashFlow = credits − debits`. Both views use the fund's cash-flow direction. A report with no matching activity returns zero and all five categories. See the [design notes](DESIGN.md).
- Fund, investor, and transaction creates return `201`, `Location`, and an `ETag`. Reposting the original transaction under the same client and external reference returns its original receipt with `200`. A different payload using that reference returns `409`.
- GET on an individual active resource returns its current `ETag`. Send it verbatim, including quotes, in the `If-Match` header on PUT and DELETE. Successful edits return a new tag. Successful deletes return `204`.
- Lists accept `limit` (default 50, range 1–100) and `offset` (default 0). Transactions use ID to break same-date ties.
- Errors use `application/problem+json`. Status codes include `400` for invalid input, `401` for a missing or unknown key, `404` for an inaccessible or missing resource, `409` for conflicting operations, `412` for a stale version, and `428` for a missing precondition.

## Build and verify

```sh
./mvnw verify
```

The build runs JUnit tests through a real HTTP server and migrated H2 database and produces `target/fund-ledger-api.jar`. GitHub Actions runs the same checks on pushes and pull requests. Start the executable with `java -jar target/fund-ledger-api.jar`.

For a local database that survives restart, run the packaged app from a writable directory with the following command. Flyway applies the same schema.

```sh
java -jar target/fund-ledger-api.jar --spring.datasource.url=jdbc:h2:file:./data/fundledger
```

`SERVER_PORT` controls the listening port. `LEDGER_KEYS_ALPHA` and `LEDGER_KEYS_BETA` set the two demo keys when the database is first initialized. Registered client keys are stored as SHA-256 digests. The local demo uses two fictional clients and contains no customer data.
