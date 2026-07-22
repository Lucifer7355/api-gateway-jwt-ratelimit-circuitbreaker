# API Gateway

A production-style **API Gateway** with **JWT auth**, **rate limiting**, **circuit breaker**, and **observability** — built for portfolio and system-design interviews.

### Design docs
- **[HLD — High Level Design](docs/HLD.md)** — architecture, request pipeline, scaling, failure modes
- **[LLD — Low Level Design](docs/LLD.md)** — entities, UML, patterns, SOLID, thread safety, class APIs

## Why interviewers love this

| Feature | How it's implemented |
|---|---|
| JWT authentication | HS256 issue/validate, roles claim, expiry, issuer binding |
| Role-based access | Per-route `requiredRoles` checked in auth filter |
| Rate limiting | Strategy: **Token Bucket** / **Sliding Window** (in-memory or Redis Lua) |
| Circuit breaker | CLOSED → OPEN → HALF_OPEN state machine per route |
| Reverse proxy | Path-prefix routing + hop-by-hop header stripping |
| Observability | Correlation IDs, Micrometer metrics, Prometheus scrape, latency timers |
| Filter pipeline | Chain of Responsibility (ordered gateway filters) |
| Fail-fast | Typed exceptions → 401 / 403 / 429 / 503 / 502 |

## Architecture

```
 Client
   │  Authorization: Bearer <JWT>
   ▼
┌──────────────────────────────────────────────────────────┐
│                     API Gateway                          │
│  Observability → Routing → Auth → RateLimit → CB+Proxy   │
└───────────────┬──────────────────────────────┬───────────┘
                │                              │
                ▼                              ▼
        Mock Upstreams                  Redis (optional)
     /upstream/orders|payments          distributed RL
```

## Tech stack

- Java 21, Spring Boot 3.4
- JJWT (HS256)
- Micrometer + Actuator + Prometheus
- Redis 7 (optional, profile `redis`) for distributed rate limits

## Quick start

### 1. Run (in-memory rate limits — no Docker needed)

```bash
# Windows (PowerShell) — if mvn is not on PATH:
$env:Path = "$env:USERPROFILE\apache-maven\apache-maven-3.9.9\bin;" + $env:Path

mvn spring-boot:run
```

App listens on **http://localhost:8080**.

### 2. Optional: Redis-backed rate limits

```bash
docker compose up -d
mvn spring-boot:run -Dspring-boot.run.profiles=redis
```

### 3. Algorithm demo (no HTTP server)

```bash
mvn -q exec:java -Dexec.mainClass=com.apigateway.demo.GatewayDemoMain
```

## Demo users

| User | Password | Roles |
|------|----------|-------|
| alice | alice-secret | USER |
| bob | bob-secret | USER, ADMIN |
| carol | carol-secret | USER |

## API examples

### Login

```bash
curl -s -X POST http://localhost:8080/auth/login ^
  -H "Content-Type: application/json" ^
  -d "{\"username\":\"bob\",\"password\":\"bob-secret\"}"
```

### Public route (no JWT)

```bash
curl -i http://localhost:8080/api/catalog
```

### Protected proxy

```bash
curl -i http://localhost:8080/api/orders ^
  -H "Authorization: Bearer <TOKEN>"
```

### Rate limit demo (payments quota is tight)

```bash
# Repeat until 429 + X-RateLimit-* headers
curl -i http://localhost:8080/api/payments -H "Authorization: Bearer <TOKEN>"
```

### Circuit breaker demo

```bash
curl -X POST "http://localhost:8080/upstream/flaky/arm?failures=6"
curl -i http://localhost:8080/api/flaky -H "Authorization: Bearer <BOB_TOKEN>"
# After threshold → 503 {"circuit":"OPEN"}
curl http://localhost:8080/admin/circuits
```

### Admin + metrics

```bash
curl http://localhost:8080/admin/health
curl http://localhost:8080/admin/routes
curl http://localhost:8080/actuator/prometheus
```

## Project layout

```
src/main/java/com/apigateway/
  api/              Auth + Admin REST
  auth/             JWT + demo users
  circuitbreaker/   State machine + registry
  config/           Properties, beans, exception advice
  demo/             Interview walkthrough Main
  filter/           CoR pipeline + servlet entry
  observability/    Micrometer counters/timers
  ratelimit/        Strategies + Redis/in-memory stores
  routing/          Route registry + upstream proxy
  upstream/         Mock microservices
  exception/        Typed gateway errors
```

## Tests

```bash
mvn test
```

## Design talking points (interview)

1. **Why a custom filter chain?** Clear CoR stages you can explain; not a black-box Spring Cloud Gateway config dump.
2. **Token Bucket vs Sliding Window?** Bucket allows controlled bursts; sliding window enforces stricter exact counts.
3. **Why Redis Lua?** Atomic multi-key ops under concurrency across gateway replicas.
4. **Circuit breaker placement?** Per-route, around upstream I/O — protect callers from cascading failures.
5. **Observability?** Correlation ID in MDC + Prometheus metrics for latency, 429s, CB transitions.

---

Built as a resume / portfolio project demonstrating edge/API platform fundamentals.
