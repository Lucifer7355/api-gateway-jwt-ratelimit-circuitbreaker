# High Level Design (HLD) — API Gateway

> Portfolio / interview document. Maps to the running Spring Boot implementation in this repo.

Related: [`LLD.md`](LLD.md)

---

## 1. Problem Understanding

Build an **edge API Gateway** that:

- Authenticates callers with **JWT**
- Enforces **per-route / per-principal rate limits**
- Protects upstreams with a **circuit breaker**
- Proxies HTTP to backend services
- Emits **correlation IDs + metrics** for observability

Comparable systems: **Kong**, **NGINX**, **Spring Cloud Gateway**, **AWS API Gateway**, **Envoy**.

---

## 2. Goals & Non-Goals

### Goals
- Correct security gate (authn + coarse authz via roles)
- Fair multi-tenant traffic shaping (rate limits)
- Fail-fast when upstreams are unhealthy (circuit breaker)
- Debuggable request path (correlation ID, route headers, Prometheus)
- Runnable locally with mock upstreams

### Non-Goals (v1)
- Full OAuth2 / OIDC authorization server
- mTLS service mesh
- GraphQL federation / gRPC transcoding
- WAF / bot detection
- Multi-region active-active config sync

---

## 3. Functional Requirements

| ID | Requirement |
|----|-------------|
| F1 | Issue JWT on login; validate Bearer tokens on protected routes |
| F2 | Enforce role requirements per route |
| F3 | Rate-limit by route + principal (user or IP) |
| F4 | Pluggable algorithms: Token Bucket, Sliding Window |
| F5 | Optional Redis-backed distributed rate limits |
| F6 | Per-route circuit breaker with CLOSED/OPEN/HALF_OPEN |
| F7 | Reverse-proxy matched routes to upstream URLs |
| F8 | Public routes without auth (e.g. catalog) |
| F9 | Admin APIs: routes, circuit snapshots, health |
| F10 | Correlation ID + Micrometer/Prometheus metrics |

---

## 4. Non-Functional Requirements

| ID | Requirement | Target |
|----|-------------|--------|
| N1 | Latency overhead | Sub-ms filter work excluding upstream RTT |
| N2 | Availability | Gateway remains up when one upstream is down (CB open) |
| N3 | Scalability | Stateless app replicas; Redis for shared RL counters |
| N4 | Security | Signed JWT, no unsigned claims trust |
| N5 | Observability | Metrics + structured logs with correlation ID |
| N6 | Testability | Pure algorithm unit tests + MockMvc integration |

---

## 5. Assumptions

1. Demo IdP is an in-memory user store (replace with real IdP later).
2. Upstreams are HTTP JSON services reachable from the gateway.
3. Clocks are roughly synchronized for JWT `exp` validation.
4. Rate-limit keys are `routeId:principal`.
5. 5xx from upstream counts as CB failure; 4xx does not.

---

## 6. High-Level Architecture

```
                         ┌────────────────────────────┐
                         │   Clients / Mobile / Web   │
                         └──────────────┬─────────────┘
                                        │ HTTPS
                                        ▼
              ┌─────────────────────────────────────────────┐
              │                 API Gateway                 │
              │  ┌───────────────────────────────────────┐  │
              │  │ Filter pipeline (Chain of Resp.)      │  │
              │  │ 1 Observability (corr-id, metrics)    │  │
              │  │ 2 Routing (longest prefix)            │  │
              │  │ 3 Authentication (JWT + roles)        │  │
              │  │ 4 Rate limiting (strategy)            │  │
              │  │ 5 Circuit breaker + reverse proxy     │  │
              │  └───────────────────────────────────────┘  │
              │  /auth/login   /admin/*   /actuator/*       │
              └───────────┬───────────────────┬─────────────┘
                          │                   │
                          ▼                   ▼
                 ┌─────────────────┐   ┌─────────────┐
                 │ Mock upstreams  │   │ Redis (opt) │
                 │ orders/payments │   │ RL counters │
                 │ catalog/flaky   │   └─────────────┘
                 └─────────────────┘
```

### Component responsibilities

| Component | Responsibility |
|-----------|----------------|
| **AuthController** | Login → JWT |
| **GatewayEntryFilter** | Servlet entry for `/api/**` |
| **GatewayEngine** | Ordered CoR execution |
| **JwtService** | Issue / validate tokens |
| **RateLimiterFactory** | Select Token Bucket / Sliding Window |
| **CircuitBreakerRegistry** | Per-route breakers |
| **RouteRegistry** | Longest-prefix match |
| **UpstreamProxy** | HTTP forward with header hygiene |
| **GatewayMetrics** | Counters + latency timers |
| **MockUpstreamController** | Demo backends |

---

## 7. Request Pipeline (sequence)

```
Client → GatewayEntryFilter
       → ObservabilityFilter   (corr-id, start timer)
       → RoutingFilter         (attach RouteDefinition)
       → AuthenticationFilter  (JWT + roles)          [skip if public]
       → RateLimitFilter       (allow/deny + headers)
       → CircuitBreakerProxyFilter
            acquirePermission()
            proxy upstream
            recordSuccess / recordFailure
       ← response + metrics
```

---

## 8. Capacity & Scaling Model

```
Gateway RPS ≈ min(CPU_bound_filter_throughput, upstream_capacity, rate_limit_quotas)
```

- **Scale edge:** add gateway replicas behind L4/L7 load balancer.
- **Shared quotas:** enable Redis profile so RL state is cluster-wide.
- **Bottlenecks:** upstream latency, Redis RTT for RL, JWT crypto (usually cheap for HS256).

---

## 9. Failure Modes

| Failure | Behavior |
|---------|----------|
| Missing/invalid JWT | 401 |
| Role mismatch | 403 |
| Quota exceeded | 429 + `Retry-After` / `X-RateLimit-*` |
| Circuit OPEN | 503 fail-fast (no upstream call) |
| Upstream timeout/down | 502; CB failure recorded |
| Redis down (redis profile) | RL calls fail → need fallback/alerts (v1 fails closed on script error) |

---

## 10. Observability

- Header `X-Correlation-Id` (generated or propagated)
- MDC key `correlationId` in logs
- Micrometer: `gateway.requests`, `gateway.latency`, `gateway.rate_limited`, `gateway.circuit.*`
- Actuator: `/actuator/health`, `/actuator/prometheus`
- Response debug headers: `X-Gateway-Route`, `X-Upstream-Url`, `X-User-Id`

---

## 11. Security Notes

- HS256 secret ≥ 256 bits
- Issuer claim required
- Expiry enforced with injectable `Clock` (testable)
- Passwords are demo-only; never ship real secrets in repo for production
- Strip hop-by-hop headers on proxy

---

## 12. Evolution Path (10M users)

1. Terminate TLS at edge; mTLS to upstreams
2. External IdP (OIDC) + JWKS validation (RS256/ES256)
3. Redis Cluster / DynamoDB for RL + config
4. Move proxy data plane to Envoy; keep this repo as control-plane/config reference
5. Add request/response transformation, canary routing, WAF rules

---

## 13. Interview Talking Points

1. Why CoR filters instead of one giant interceptor?
2. Where does authz belong — gateway vs service?
3. Token bucket vs leaky bucket vs sliding log?
4. How does HALF_OPEN prevent thundering herd?
5. What is the consistency model of distributed rate limits?
