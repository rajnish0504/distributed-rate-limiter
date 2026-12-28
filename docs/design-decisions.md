# Design Decisions

## 1. Java 17 and Spring Boot

**Decision:** Use Java 17 with Spring Boot for backend development.

**Reason:**
- Mature ecosystem for building REST APIs.
- Built-in dependency injection and application configuration.
- Spring Boot Actuator provides monitoring capabilities.
- Supports independent application instances for horizontal scaling.

## 2. Token Bucket Algorithm

**Decision:** Use the Token Bucket algorithm.

**Reason:**
- Supports controlled burst traffic.
- Allows requests at a configured refill rate.
- Simple to implement and maintain.
- Provides predictable rate-limiting behaviour.

**Current Configuration:**
- Bucket capacity: 20 tokens.
- Refill rate: 100 tokens per minute.

## 3. Redis for Distributed State

**Decision:** Use Redis to store token bucket state.

**Reason:**
- Fast in-memory data access.
- Shared state across multiple backend instances.
- Avoids maintaining separate token counts in each server.
- Supports atomic operations through Lua scripting.

**Implementation:** A Lua script performs token refill, availability checking, and token consumption atomically.

## 4. MySQL for API Key Storage

**Decision:** Use MySQL for API key persistence.

**Reason:**
- Relational database support.
- Persistent API key storage.
- Indexed lookup for API key hashes.
- Reliable data management.

API keys are hashed before database lookup to avoid storing raw API keys as lookup values.

## 5. NGINX for Load Balancing

**Decision:** Use NGINX as the entry point and load balancer.

**Reason:**
- Distributes incoming requests across backend instances.
- Supports round-robin load balancing.
- Separates request routing from application processing.
- Allows additional backend instances to be configured.

The current implementation uses three Spring Boot instances on ports 8081, 8082, and 8083.

## 6. Atomic Redis Lua Script

**Decision:** Execute Token Bucket operations using a Redis Lua script.

**Reason:**

Without atomic execution, concurrent requests could read and update token counts simultaneously, potentially producing inconsistent results.

Lua scripting ensures that the complete token bucket operation executes atomically inside Redis.

## 7. Fail-Closed Strategy

**Decision:** Reject requests when Redis is unavailable.

**Reason:**

Allowing requests without checking the rate limit could let clients bypass request restrictions.

The application returns HTTP 503 Service Unavailable when Redis cannot process the rate-limit operation.

This behaviour was verified during failure testing.

## 8. Docker

**Decision:** Use Docker for Redis and NGINX.

**Reason:**
- Simplifies service startup and management.
- Provides consistent service environments.
- Makes local development and testing easier.

## 9. k6 for Load Testing

**Decision:** Use k6 to generate concurrent API traffic.

**Reason:**
- Supports virtual users and staged load tests.
- Measures request throughput and latency.
- Reports HTTP failures and response-time percentiles.
- Helps evaluate system behaviour under load.

## 10. Performance and Scalability Considerations

The architecture is designed with horizontal scaling in mind.

Multiple backend instances share rate-limit state through Redis.

Local load testing demonstrated approximately 217 requests per second in the final test.

Two requests encountered 60-second timeouts, recorded by NGINX as HTTP 499.

The current benchmark is a local development measurement, not proof of production capacity at 100 million requests per minute.

Further distributed deployment and load testing would be required to validate that target.