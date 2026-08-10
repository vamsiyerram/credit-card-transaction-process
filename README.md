# Credit Card Transaction Processing Platform

Implementation of the payments architecture design:
`merchant -> gateway -> orchestrator (saga) -> vault / fraud / ledger / network adapter -> mock issuer`,
plus the capture -> outbox -> Kafka -> settlement -> reconciliation pipeline.

Disputes/chargebacks and notifications/analytics are not built yet - see "Not
built yet" below.

## Services

| Service | Port | Owns | Role |
|---|---|---|---|
| `gateway` | 8080 | - (stateless) | Edge: API-key auth, idempotency guard, identity forwarding, rate limiting, circuit breaker |
| `orchestrator` | 8081 | `orchestrator_db` | Saga: drives tokenize -> fraud -> hold -> network, persists saga state, compensates. Thin pass-through for capture. |
| `vault` | 8082 | `vault_db` | Tokenizes PAN (AES-256-GCM), never returns raw PAN again |
| `fraud-engine` | 8083 | - (stateless) | Rule-based risk scoring |
| `ledger` | 8084 | `ledger_db` | Places/releases/captures holds; owns the transactional outbox + relay |
| `network-adapter` | 8085 | - (in-memory) | Mock ISO 8583 issuer: authorize + reversal (0400-style compensation) |
| `settlement` | 8086 | `settlement_db` | Windowed aggregator: batches captured txns, writes the clearing file, emits `TransactionSettled`, generates + uploads a PDF receipt per transaction to S3 |
| `reconciliation` | 8087 | `reconciliation_db` | Matches `TransactionCaptured` against `TransactionSettled` per transaction |
| `feature-flags` | - (library) | - | Shared A/B-testing module: AWS AppConfig-backed, local-file fallback. Opt-in dependency (gateway, orchestrator, fraud-engine only) |

Infra: Postgres (one instance, separate DB per stateful service - no shared
database across bounded contexts), Redis (gateway idempotency lock), Kafka/
Zookeeper (settlement event backbone). AWS AppConfig is optional - every
service runs fully locally without it (see "Feature flags / A-B testing").

## Request flow

### 1. Authorization (synchronous, ~1-2s)

```
POST /v1/payments/authorize
  -> Gateway (X-Api-Key auth, Idempotency-Key guard, rate limit, circuit breaker)
  -> Orchestrator saga:
       1. Vault.tokenize(pan)              -> token           [compensatable: no-op, nothing committed]
       2. Fraud.score(token, amount)       -> decision         [DECLINE short-circuits, nothing to compensate]
       3. Ledger.placeHold(...)            -> holdId           [compensate: release hold]
       4. Network.authorize(stan, ...)     -> approved/declined [THE PIVOT - outcome commits here]
            - approved            -> APPROVED, hold stays (captured later)
            - issuer declined     -> release hold, DECLINED
            - timeout/exception   -> reverse(stan) + release hold, DECLINED
  <- 200 { transactionId, status, authCode | declineReason }
```

Every step is persisted to `authorization_sagas` before moving to the next, so
a crash mid-flight leaves a recoverable trail. `SagaRecoveryService` runs every
15s (configurable) and compensates any saga stuck in a non-terminal status for
more than 10s - the crash-recovery backstop described in the design.

### 2. Capture -> settlement -> reconciliation (asynchronous)

```
POST /v1/payments/{transactionId}/capture
  -> Orchestrator (thin pass-through, confirms saga is APPROVED)
  -> Ledger.capture(holdId):
       - hold ACTIVE -> CAPTURED, in the SAME db transaction:
       - INSERT outbox_events row (TransactionCaptured)        <- transactional outbox
  -> OutboxRelay (polling publisher, every 2s):
       SELECT ... WHERE published=false FOR UPDATE SKIP LOCKED
       -> Kafka topic ccx.transaction.captured (keyed by merchantId)
       -> mark published
  -> Settlement (Kafka consumer, idempotent on eventId):
       -> stores as PENDING_SETTLEMENT
       -> every 10s (simulated network cutoff): batches all pending,
          writes a clearing file (./settlement-files/batch-<id>.csv),
          marks SETTLED, emits TransactionSettled per txn (Kafka)
  -> Reconciliation (consumes both topics):
       -> upserts a record per (merchantId, merchantTxnRef)
       -> MATCHED once both captured_at and settled_at are present
       -> ANOMALY_SETTLED_WITHOUT_CAPTURE if a settlement arrives with no capture on record
```

## Payment receipts (settlement -> S3)

Right after `SettlementBatchService` marks a `CapturedTransaction` `SETTLED`
(same loop that writes the clearing file and emits `TransactionSettled`), it
renders a one-page PDF receipt (`ReceiptPdfGenerator`, Apache PDFBox) and
uploads it to S3 (`S3ReceiptStore`, AWS SDK v2) at
`s3://<bucket>/receipts/<merchantId>/<transactionId>.pdf`. A `receipts` row
(`settlement_db`) tracks `PENDING` -> `UPLOADED`/`FAILED` per transaction.

Generation/upload failure is caught and recorded as `Receipt.status=FAILED`
with the error message - it never fails or rolls back the settlement batch
itself (same "degrade, don't crash" philosophy as `AppConfigFeatureFlagService`).
There's no automatic retry; a `FAILED` receipt stays failed unless you rerun
generation manually.

```
GET /settlement/receipts/{merchantId}/{merchantTxnRef}
  -> 200 application/pdf (Content-Disposition: attachment) if UPLOADED
  -> 404 if no receipt exists yet, or generation/upload failed
```

This reads the object from S3 on every call (no local caching) - see
`ReceiptService.download`.

**Real AWS S3 only** - no LocalStack. `infra/terraform/s3.tf` provisions the
bucket (public access blocked, SSE-S3 encryption) and a scoped read/write IAM
policy; see `infra/terraform/README.md`. Not applied by default, same as
AppConfig: until you `terraform apply` and export `SETTLEMENT_RECEIPTS_BUCKET`,
`settlement` still boots and settles batches normally - only the receipt
step fails per-transaction.

## Feature flags / A-B testing

`feature-flags` is a standalone module (not bundled into `common`, since only
some services need it) exposing one interface:

```java
public interface FeatureFlagService {
    boolean isEnabled(String flagKey, boolean defaultValue);
    String getVariant(String flagKey, String bucketingKey, String defaultVariant);
}
```

`getVariant` deterministically buckets `bucketingKey` (a merchantId) into one
of the flag's weighted variants - `hash(flagKey + bucketingKey) mod totalWeight`,
then walk cumulative weights. Same merchant, same flag -> always the same
variant (sticky A/B assignment), without persisting assignments anywhere.

Two providers behind that interface, both loaded from the same JSON shape:

- **`LocalFileFeatureFlagService`** - reads `feature-flags-default.json`
  (bundled in the module's jar) once at startup. This is what every service
  uses out of the box.
- **`AppConfigFeatureFlagService`** - polls AWS AppConfig via the
  `AppConfigData` session API (`StartConfigurationSession` +
  `GetLatestConfiguration`, the current non-deprecated way to read AppConfig).
  Enabled per-service via `feature-flags.aws.enabled=true` plus the IDs from
  `infra/terraform` (see below). Wrapped by `FallbackFeatureFlagService`,
  which serves the local file until AppConfig has fetched successfully at
  least once - a Terraform stack you haven't applied yet, or an AppConfig
  outage, degrades to local defaults rather than failing the service.

Three flags, wired into three services:

| Flag | Service | Variants | Effect |
|---|---|---|---|
| `fraud-scoring-strategy` | fraud-engine | `v1-threshold` (70%) / `v2-weighted` (30%) | v1 is the original discrete amount-threshold scorer; v2 is a continuous log-curve score. `FraudScoreResponse.scoringVariant` reports which one ran. |
| `fraud-fail-policy` | orchestrator | `OPEN` (100%) / `CLOSED` | Replaces a static `application.yml` value - `FraudClient` now resolves this per-merchant at the moment the fraud-engine call actually fails, so the fail-open/fail-closed decision can vary by merchant cohort without a redeploy. |
| `gateway-rate-limit-profile` | gateway | `standard` (80%, 100 req/s) / `strict` (20%, 20 req/s) | `FlagDrivenRateLimitFilter` replaces the old static Redis `RequestRateLimiter` route filter with an in-memory per-merchant fixed-window limiter sized off the flag. |

Default flag weights live in `feature-flags/src/main/resources/feature-flags-default.json`;
the same content is mirrored (and must be kept in sync) in
`infra/terraform/appconfig.tf`'s `locals.flags_config`.

### AWS AppConfig setup

This was built and tested with **no AWS credentials available** in the
building environment - the Terraform in `infra/terraform/` has not been
applied. See `infra/terraform/README.md` for how to apply it with your own
AWS account and wire the resulting IDs into each service's environment.
Until then, every service just uses the bundled local JSON - functionally
identical flag behavior, just not centrally editable from AWS.

### Seeing the A/B split yourself

```bash
# fraud-engine: different merchants land on different scoring variants
curl -X POST http://localhost:8083/fraud/score -H "Content-Type: application/json" \
  -d '{"token":"t","merchantId":"merchant-001","amount":9500,"currency":"USD"}'
# -> v1-threshold merchants: {"decision":"DECLINE","riskScore":95,"scoringVariant":"v1-threshold"}
# -> v2-weighted merchants:  {"decision":"REVIEW","riskScore":88,"scoringVariant":"v2-weighted"}

# gateway: merchant-test-1 (registered under demo-key-merchant-003) lands on
# the "strict" (20 req/s) rate-limit variant with the default flag weights -
# fire a concurrent burst and some requests come back 429.
```

## Simplifications vs. the original design (and why)

- **mTLS -> API key.** The original design terminates TLS with client-cert
  auth at the gateway. Standing up a local CA and issuing certs adds friction
  without changing the architecture, so `ApiKeyAuthenticationFilter` reads a
  shared `X-Api-Key` header and resolves it to a merchant id instead. Every
  filter downstream of it (idempotency, identity forwarding, rate limiting)
  only ever reads the `merchantId` exchange attribute it sets - swapping in
  real mTLS later means replacing this one filter, nothing else.
- **REVIEW fraud decisions proceed like APPROVE.** The design calls out three
  fraud outcomes; a real system would route REVIEW to manual queues. Here it
  just proceeds through the saga (still recorded on the saga row).
- **network-adapter state is in-memory**, not persisted. It only needs to
  survive within one running process to make retries/reversals idempotent
  for this slice; a production adapter would persist authorizations.
- **Polling publisher instead of Debezium/CDC for the outbox relay.** The
  design recommends log-based CDC (Debezium tailing the Postgres WAL) for
  volume, but that needs a Kafka Connect worker and connector registration -
  real extra infra for a demo with no volume to speak of. `OutboxRelay` is a
  `@Scheduled` poller inside the ledger service instead
  (`SELECT ... FOR UPDATE SKIP LOCKED`, every 2s). The outbox table shape
  (aggregate id/type, partition key, payload) doesn't change if this is later
  swapped for Debezium's outbox event router SMT.
- **No schema registry.** Events are JSON strings on plain Kafka topics, not
  Avro/Protobuf through a registry. Fine at this scale; would matter once
  multiple independently-deployed consumers need contract evolution guarantees.
- **Gateway rate limiting is an in-memory fixed-window counter, not the
  Redis-backed token-bucket Lua script used before.** Making the *limit
  values* flag/variant-driven per merchant isn't something Spring Cloud
  Gateway's `RequestRateLimiter` filter factory supports out of the box (it
  resolves one static config per route, not per request), and reimplementing
  its Redis Lua script for two dynamically-selected configs would be a lot of
  code for what this is actually demonstrating - the flag-driven variant
  selection, not distributed rate-limiting correctness. Fine for one gateway
  instance; revisit before scaling out horizontally.
- **Settlement is unconditionally successful.** There's no real network to
  submit a clearing file to, so every batched transaction settles. A real
  settlement service also consumes an issuer return/response file and can
  emit `TransactionReturned`.

## Running it

Requires Docker, Java 21+, Maven.

```bash
mvn clean install -DskipTests
docker compose up -d postgres redis zookeeper kafka
```

Wait for Postgres to report healthy (`docker ps`), then start each service
(each reads its own `application.yml`, no extra flags needed):

```bash
java -jar vault/target/vault.jar &
java -jar fraud-engine/target/fraud-engine.jar &
java -jar ledger/target/ledger.jar &
java -jar network-adapter/target/network-adapter.jar &
java -jar settlement/target/settlement.jar &
java -jar reconciliation/target/reconciliation.jar &
java -jar orchestrator/target/orchestrator.jar &   # after the five above are healthy
java -jar gateway/target/gateway.jar &             # after orchestrator is healthy
```

Each exposes `/actuator/health`. Demo API keys are in
`gateway/src/main/resources/application.yml` (`demo-key-merchant-001` ->
`merchant-001`).

## Test scenarios (magic amounts)

The fraud engine and mock issuer use amount thresholds as reproducible test
hooks - no test-only endpoints or flags needed:

| Amount | Result |
|---|---|
| anything < 1000 | fraud APPROVE, issuer approves -> `APPROVED` |
| >= 1000 and < 9000 | fraud REVIEW (proceeds anyway) |
| >= 9000 | fraud `DECLINE` -> `FRAUD_DECLINE`, no hold ever placed |
| exactly `5000.00` | fraud passes, issuer declines -> `ISSUER_DECLINE_INSUFFICIENT_FUNDS`, hold released |
| exactly `4444.00` | issuer sleeps 5s but the orchestrator's read-timeout is 2s -> `NETWORK_TIMEOUT_COMPENSATED`, hold released + reversal fired |

Example - full approve + capture + settle flow through the gateway:

```bash
curl -X POST http://localhost:8080/v1/payments/authorize \
  -H "Content-Type: application/json" \
  -H "X-Api-Key: demo-key-merchant-001" \
  -H "Idempotency-Key: idem-001" \
  -d '{"merchantId":"merchant-001","merchantTxnRef":"txn-001","pan":"4111111111111111","amount":50.00,"currency":"USD"}'
# -> {"transactionId":"<id>", "status":"APPROVED", ...}

curl -X POST http://localhost:8081/v1/payments/<id>/capture
# -> {"holdId":"...", "status":"CAPTURED"}

# wait a few seconds for the outbox relay (2s) + settlement cutoff (10s)
curl "http://localhost:8087/reconciliation/status?merchantId=merchant-001&merchantTxnRef=txn-001"
# -> {"status":"MATCHED", "capturedAt":"...", "settledAt":"...", "batchId":"..."}
```

Replaying the same authorize request (same `merchantId`+`merchantTxnRef`)
returns the identical `transactionId` and result from the orchestrator's saga
table - true idempotent replay, not just a gateway-level dedupe. The gateway's
own `Idempotency-Key` lock (Redis, 60s TTL) is a *separate*, shorter-lived
protection against near-simultaneous concurrent duplicates (e.g. a
double-click) - firing two requests with the same `Idempotency-Key` at the
same time returns one `200` and one `409 Duplicate request in progress`.
Capturing an already-captured transaction is also idempotent (same response,
no duplicate outbox row); capturing a transaction that isn't `APPROVED`
returns `409`.

## Postman collection

`postman/CCX-Credit-Card-Transaction-Process.postman_collection.json` +
`postman/CCX-Local.postman_environment.json` cover every endpoint across all 8
services, including the gateway's auth/idempotency failure cases, the magic-
amount test scenarios, and a "Full Flow - Happy Path" folder that chains
authorize -> capture -> settlement -> reconciliation via environment
variables. Import both files into Postman and select the "CCX Local"
environment before sending requests.

## Not built yet

From the original architecture discussion, still open:

- Receipt upload retry (a `FAILED` `receipts` row is never automatically retried)
- Disputes/chargebacks (Temporal/Camunda-based durable workflow with SLA timers)
- Notifications/analytics consumers off the same Kafka event stream
- Schema registry (Avro/Protobuf) for event contracts
- Real mTLS, HMAC request signing, WAF/DDoS at the gateway
- Debezium/CDC as the outbox relay (currently a polling publisher - see above)
