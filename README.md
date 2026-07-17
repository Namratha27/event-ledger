# Event Ledger

Java/Spring Boot implementation of a two-service Event Ledger system.

## Architecture

- Event Gateway API (`event-gateway`, port `8080`) is the public service. It validates incoming events, enforces idempotency by `eventId`, stores accepted events in its own H2 database, propagates trace IDs, and synchronously calls Account Service.
- Account Service (`account-service`, port `8081`) is the internal service. It stores transactions in its own H2 database and computes balances as `CREDIT - DEBIT` from stored transaction history.

The services communicate only over REST. They do not share a database or in-process state.

## API Contracts

Event Gateway:

- `POST /events` accepts a transaction event. New events return `201 Created`; duplicate `eventId` submissions return the original event with `200 OK` and do not call Account Service again.
- `GET /events/{id}` returns a single stored event or `404 Not Found`.
- `GET /events?account={accountId}` returns Gateway-local events for the account ordered by `eventTimestamp`.
- `GET /accounts/{accountId}/balance` proxies the balance query to Account Service, returns `503 Service Unavailable` if Account Service cannot be reached, and returns `502 Bad Gateway` if Account Service rejects the request with a 4xx response.
- `GET /health` returns service status and database type.
- `GET /metrics` returns request counters by endpoint.

Account Service:

- `POST /accounts/{accountId}/transactions` applies an idempotent transaction to an account.
- `GET /accounts/{accountId}/balance` returns current balance as `sum(CREDIT) - sum(DEBIT)`.
- `GET /accounts/{accountId}` returns account details and chronological transaction history.
- `GET /health` returns service status and database type.
- `GET /metrics` returns request counters by endpoint.

## Requirements

- Java 17
- Maven
- Docker and Docker Compose, optional

## Run Locally

From this directory:

```bash
mvn test
mvn -pl account-service spring-boot:run
mvn -pl event-gateway spring-boot:run
```

Run the two `spring-boot:run` commands in separate terminals.

## Run With Docker Compose

```bash
docker compose up --build
```

Gateway: `http://localhost:8080`

Account Service: `http://localhost:8081`

## Example Request

```bash
curl -i -X POST http://localhost:8080/events \
  -H 'Content-Type: application/json' \
  -H 'X-Trace-Id: demo-trace-1' \
  -d '{
    "eventId": "evt-001",
    "accountId": "acct-123",
    "type": "CREDIT",
    "amount": 150.00,
    "currency": "USD",
    "eventTimestamp": "2026-05-15T14:02:11Z",
    "metadata": {"source": "mainframe-batch", "batchId": "B-9042"}
  }'
```

Duplicate submissions use the same `POST /events` request body and return `200 OK` with the original stored event instead of applying the transaction again.

Validation errors return `400 Bad Request`:

```bash
curl -i -X POST http://localhost:8080/events \
  -H 'Content-Type: application/json' \
  -d '{
    "eventId": "evt-invalid",
    "accountId": "acct-123",
    "type": "CREDIT",
    "amount": 0,
    "currency": "USD",
    "eventTimestamp": "2026-05-15T14:02:11Z"
  }'
```

Example error body:

```json
{
  "timestamp": "2026-05-15T14:02:12Z",
  "status": 400,
  "error": "amount must be greater than 0.00"
}
```

Useful endpoints:

- `POST /events`
- `GET /events/{id}`
- `GET /events?account={accountId}`
- `GET /accounts/{accountId}/balance` through the Gateway
- `GET /accounts/{accountId}` on Account Service for account details and transaction history
- `GET /health`
- `GET /metrics`, which returns JSON request counters keyed by endpoint, for example `{"POST /events":3,"GET /health":1}`

## Requirement Coverage

- Idempotency: `eventId` is the primary key in both services. The Gateway returns the stored original event on duplicate submissions and does not re-apply the transaction.
- Out-of-order events: Gateway and Account Service query histories ordered by `eventTimestamp`; balance is computed from all stored transactions, so arrival order does not affect the result.
- Validation: required fields, non-empty `currency`, positive amount, and `CREDIT`/`DEBIT` enum values are validated. Invalid requests return `400 Bad Request` with an error message.
- Service separation: the services are separate Spring Boot applications with separate H2 in-memory databases and communicate by REST only.
- Trace propagation: Gateway accepts or generates `X-Trace-Id`, returns it to the client, and sends it to Account Service in the outbound HTTP call.
- Structured logging: both services write JSON-shaped logs with timestamp, level, service name, logger, message, and trace ID.
- Graceful degradation: when Account Service is unavailable, `POST /events` and proxied balance queries return `503`; Gateway-local reads still work.
- Docker Compose: `docker-compose.yml` starts both services.
- Automated tests: `mvn test` covers idempotency, out-of-order ordering, balance computation, validation, Account Service failure handling, trace propagation, and Gateway-to-Account HTTP client behavior.

## Resiliency Choice

The Gateway uses timeout plus retry with linear backoff for Account Service calls. The HTTP client uses a 500 ms connect timeout and an 800 ms read timeout. Transaction apply calls are attempted up to three times with 100 ms, 200 ms, and 300 ms backoff waits between failed attempts. If the service remains unavailable, the Gateway returns `503 Service Unavailable`; local event reads still work because they only depend on the Gateway database.

Gateway retries only transient downstream failures such as connection/read failures and Account Service 5xx responses. If Account Service returns a 4xx rejection, the Gateway treats that as an internal contract mismatch, does not retry it, and returns `502 Bad Gateway`.

This was chosen over a circuit breaker for this scope because it is simpler to reason about in a small demo while still preventing hangs, bounding retry work, and producing a clear `503` response when the downstream service remains unavailable.

Known tradeoff: there is no shared circuit breaker state, so if Account Service is down for an extended period, each new `POST /events` request still pays its own bounded retry cost before returning `503`. A production version would add a circuit breaker to fail fast during sustained outages.

## Observability

Both services:

- accept or generate an `X-Trace-Id`
- include the trace ID in JSON-shaped structured logs
- expose `GET /health`
- expose custom request counters at `GET /metrics`

## Tests

```bash
mvn test
```

Coverage includes validation, idempotency, out-of-order event listing, balance computation, Account Service failure handling, trace propagation, and Gateway-to-Account client integration behavior.
