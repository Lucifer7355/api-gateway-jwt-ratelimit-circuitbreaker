# Low Level Design (LLD) — API Gateway

> Class/module-level design matching the Java 21 + Spring Boot codebase.

Related: [`HLD.md`](HLD.md)

---

## 1. Problem Understanding

Design the **classes, concurrency controls, patterns, and APIs** for an API Gateway that validates JWTs, rate-limits traffic, trips circuit breakers, and proxies HTTP — with code that is easy to unit-test and explain in interviews.

---

## 2. Functional Requirements (LLD-scoped)

1. Issue and validate JWT (`JwtService`)
2. Match routes by longest path prefix (`RouteRegistry`)
3. Run ordered filters (`GatewayEngine` + CoR)
4. Rate-limit via interchangeable strategies
5. Maintain per-route circuit breaker state machine
6. Proxy requests and map errors to HTTP statuses
7. Expose admin/read models for routes and circuits

---

## 3. Non-Functional Requirements (LLD-scoped)

- Thread-safe shared RL + CB state
- Injectable `Clock` for deterministic tests
- No business logic in controllers beyond delegation
- Fail-fast validation with typed exceptions

---

## 4. Assumptions

- Spring discovers all `GatewayFilter` beans; `@Order` defines pipeline
- `/api/**` handled by `GatewayEntryFilter` (does not continue servlet chain)
- Mock upstreams live in the same JVM for demo simplicity

---

## 5. End-to-End Flow (class level)

### Login

```
AuthController.login
  → DemoUserStore.authenticate
  → JwtService.issueToken
  → TokenResponse
```

### Proxied API call

```
GatewayEntryFilter.doFilterInternal
  → CachedBodyHttpServletRequest
  → GatewayEngine.execute
      → ObservabilityFilter
      → RoutingFilter → RouteRegistry.requireMatch
      → AuthenticationFilter → JwtService.validateAndParse
      → RateLimitFilter → RateLimiterFactory.defaultLimiter.tryAcquire
      → CircuitBreakerProxyFilter
            → CircuitBreaker.acquirePermission
            → UpstreamProxy.forward
            → CircuitBreaker.recordSuccess|recordFailure
  → write response / typed error JSON
```

---

## 6. Core Entities

### 6.1 `RouteDefinition`

| Aspect | Detail |
|--------|--------|
| **Responsibilities** | Immutable route config: prefix, upstream, auth, roles, RL policy knobs |
| **Associations** | Used by registry + filters |
| **Cardinality** | 1 route → many requests |
| **Ownership** | Loaded from `GatewayProperties`, owned by `RouteRegistry` |
| **Lifecycle** | Created at startup; immutable thereafter |
| **Aggregation vs Composition** | Value object / config aggregate |
| **Inheritance** | None |

### 6.2 `AuthenticatedUser`

| Aspect | Detail |
|--------|--------|
| **Responsibilities** | Subject + roles after JWT validation |
| **Lifecycle** | Per-request; stored in `GatewayContext` |

### 6.3 `CircuitBreaker`

| Aspect | Detail |
|--------|--------|
| **Responsibilities** | State machine + sliding outcome window |
| **Associations** | 1 per route id via registry |
| **Thread safety** | `ReentrantLock` around transitions |

### 6.4 `RateLimitPolicy` / `RateLimitResult`

Immutable value objects for algorithm inputs/outputs.

### 6.5 Enums

- `CircuitState`: CLOSED, OPEN, HALF_OPEN  
- `RateLimitAlgorithm`: TOKEN_BUCKET, SLIDING_WINDOW  

---

## 7. UML

### 7.1 Filter pipeline

```
GatewayEntryFilter
        │
        ▼
  GatewayEngine ──► List<GatewayFilter> (ordered)
                        │
        ┌───────────────┼───────────────────────────┐
        ▼               ▼               ▼           ▼
 Observability     Routing      Authentication  RateLimit
        │               │               │           │
        └───────────────┴───────────────┴─────► CircuitBreakerProxy
                                                      │
                                                      ▼
                                               UpstreamProxy
```

### 7.2 Rate limiting

```
RateLimiter <<interface>>
     ▲
     │
 ┌───┴────┐
 │        │
TokenBucket   SlidingWindow
     │            │
     └─────┬──────┘
           ▼
   RateLimiterStore
      ▲         ▲
InMemoryStore  RedisStore (Lua)
```

### 7.3 Circuit breaker states

```
          failures >= threshold
   CLOSED ─────────────────────► OPEN
     ▲                            │
     │                     timeout elapsed
     │                            ▼
     └────── success thresh ── HALF_OPEN
                ▲                 │
                │            probe failure
                │                 ▼
                └────────────── OPEN
```

---

## 8. Folder Structure

```
src/main/java/com/apigateway/
  api/ dto/
  auth/
  circuitbreaker/
  config/
  demo/
  exception/
  filter/
  observability/
  ratelimit/
  routing/
  upstream/
```

---

## 9. Pattern Selection

| Pattern | Used? | Reason |
|---------|-------|--------|
| **Chain of Responsibility** | YES | Gateway filter pipeline |
| **Strategy** | YES | Rate limit algorithms |
| **Factory / Registry** | YES | `RateLimiterFactory`, `CircuitBreakerRegistry`, `RouteRegistry` |
| **State** | YES | Circuit breaker states (explicit enum + transitions) |
| **Dependency Injection** | YES | Spring constructor injection |
| **Template Method** | NO | Filters don't share a skeletal algorithm beyond CoR |
| **Observer** | NO | No multi-subscriber domain events in v1 (metrics via Micrometer instead) |
| **Decorator** | NO | Filters are composition in a chain, not nested decorators |
| **Proxy** | YES (conceptual) | `UpstreamProxy` is a remote proxy to backends |
| **Facade** | YES (light) | `GatewayEngine` facades ordered filters |
| **Singleton** | NO | Spring beans are sufficient; no eager static singletons |
| **Builder** | NO | Records / constructors are clearer for small DTOs |
| **Command** | NO | No queuing/undo of requests |
| **Adapter** | NO | No legacy interface translation |
| **Composite** | NO | Flat filter list |
| **Flyweight** | NO | No massive fine-grained shared objects |
| **Mediator** | NO | Pipeline is linear |
| **Memento** | NO | No undo snapshots |
| **Visitor** | NO | No AST-like structure |
| **Prototype** | NO | Immutable configs copied via constructors |
| **Abstract Factory** | NO | Single factory map is enough |
| **Circuit Breaker** | YES | Core reliability pattern |

---

## 10. SOLID

| Principle | Where applied |
|-----------|---------------|
| **S** | `JwtService`, `UpstreamProxy`, `CircuitBreaker` each have one reason to change |
| **O** | New RL algorithm → implement `RateLimiter` + register in factory |
| **L** | Store implementations interchangeable behind `RateLimiterStore` |
| **I** | Narrow interfaces: `RateLimiter`, `GatewayFilter`, `RateLimiterStore` |
| **D** | Filters depend on abstractions (`JwtService`, factory, registry), not Redis details |

---

## 11. Thread Safety

| Shared state | Approach |
|--------------|----------|
| Route registry | `ConcurrentHashMap` + `CopyOnWriteArrayList` rebuilt on register |
| In-memory RL buckets | Per-key `ReentrantLock` |
| Circuit breaker | `ReentrantLock` for state + window |
| CB registry | `ConcurrentHashMap.computeIfAbsent` |
| Redis RL | Atomic Lua scripts |
| Metrics | Micrometer thread-safe registry |

Race avoided: CB open check + transition under same lock; RL consume+refill atomic per key.

---

## 12. Validation & Errors

| Exception | HTTP | When |
|-----------|------|------|
| `UnauthorizedException` | 401 | Bad/missing/expired JWT |
| `ForbiddenException` | 403 | Role mismatch |
| `RateLimitExceededException` | 429 | Quota exhausted |
| `CircuitOpenException` | 503 | Breaker open |
| `RouteNotFoundException` | 404 | No prefix match |
| `UpstreamException` | 502 | I/O failure to upstream |

Fail-fast: policy constructors reject non-positive capacities/thresholds.

---

## 13. Key Class APIs

### `JwtService`
- `String issueToken(String subject, List<String> roles)`
- `AuthenticatedUser validateAndParse(String token)`

### `RateLimiter`
- `RateLimitResult tryAcquire(String key, RateLimitPolicy policy)`

### `CircuitBreaker`
- `void acquirePermission()`
- `void recordSuccess()` / `void recordFailure()`
- `CircuitState state()`

### `RouteRegistry`
- `Optional<RouteDefinition> match(String path)`
- `RouteDefinition requireMatch(String path)`

### `GatewayFilter`
- `void filter(GatewayContext ctx, GatewayFilterChain chain)`

---

## 14. Test Strategy

| Layer | What |
|-------|------|
| Unit | JWT expiry/tamper, RL refill, CB transitions, longest-prefix routing |
| Integration (MockMvc) | Public catalog, 401, login→proxy, 403 role, 429 quota, CB 503 |
| Demo Main | Interview walkthrough of algorithms without Spring |

---

## 15. Review / Trade-offs

**Why not Spring Cloud Gateway?**  
SCG is production-proven, but a custom CoR pipeline is clearer for interviews and shows you understand the internals.

**Why HS256?**  
Simple demo crypto; production would use asymmetric keys + JWKS.

**Why in-process upstreams?**  
Zero-ops local demo; swap `upstream` URLs to real services without code changes.

**Future extensions**
- Request/response transformers
- Canary / weighted routing
- Distributed CB state (Redis) for multi-node consistency
- Adaptive rate limits based on upstream latency

---

## 16. Interview Mode

**Why this design?**  
Separates cross-cutting edge concerns into testable stages with explicit patterns (CoR, Strategy, State).

**How to distribute?**  
Stateless gateway replicas + Redis RL; sticky sessions unnecessary.

**How to persist?**  
Routes/config in DB or GitOps; RL/CB are operational state (Redis/memory), not business durable data.

**What would a Staff Engineer improve?**  
Fail-open vs fail-closed Redis policy, bulkheading thread pools per route, hedged requests, and formal SLOs on gateway p99.
