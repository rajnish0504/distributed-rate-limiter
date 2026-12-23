# Distributed Rate Limiter

## Problem Statement

Design a scalable distributed rate limiter capable of
handling 100 million API requests per minute.

## Functional Requirements

1. API key-based authentication.
2. Customer identification.
3. Configurable request limits.
4. Token Bucket rate limiting algorithm.
5. Burst traffic support.
6. HTTP 429 response when the limit is exceeded.
7. Distributed rate limiting across multiple servers.
8. Shared state management using Redis.
9. Load balancing using Nginx.
10. Failure handling for server and Redis outages.

## Non-Functional Requirements

1. Low request latency.
2. Horizontal scalability.
3. High availability.
4. Fault tolerance.
5. Distributed consistency.
6. Performance monitoring.
7. Support for high traffic volumes.

## Initial Technology Stack

- Java 17
- Spring Boot
- MySQL
- Redis
- Nginx
- Docker
- k6