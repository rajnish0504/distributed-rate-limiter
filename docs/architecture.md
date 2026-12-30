# Distributed Rate Limiter – System Architecture

[![Architecture diagram of rajnish0504/distributed-rate-limiter](https://gitdiagram.com/rajnish0504/distributed-rate-limiter/diagram.png)](https://gitdiagram.com/rajnish0504/distributed-rate-limiter?utm_source=readme&utm_medium=picture)

## 1. Overview

The Distributed Rate Limiter is a Java-based system designed to control API request traffic across multiple backend instances.

It uses the Token Bucket algorithm with Redis as shared storage to maintain consistent rate-limiting state across distributed application instances.

The architecture includes NGINX for load balancing, Spring Boot for API processing, Redis for distributed rate limiting, and MySQL for API key storage.

## 2. High-Level Architecture

```text
                 API Client
                     |
                     |
              HTTP Request
                     |
                     v
              NGINX Load Balancer
                  Port 8088
                     |
          +----------+----------+
          |          |          |
          v          v          v
       Server 1   Server 2   Server 3
        :8081      :8082      :8083
          |          |          |
          +----------+----------+
                     |
              Spring Boot API
                     |
          +----------+----------+
          |                     |
          v                     v
       MySQL                   Redis
     API Key Data          Token Bucket State
```

## 3. Main Components

### 3.1 NGINX Load Balancer

- Receives incoming API requests on port 8088.
- Distributes requests across three Spring Boot instances.
- Uses round-robin load balancing.
- Acts as the entry point for client requests.

### 3.2 Spring Boot Application

The backend is developed using Java 17 and Spring Boot.

Three application instances run independently:

- Instance 1: Port 8081
- Instance 2: Port 8082
- Instance 3: Port 8083

Responsibilities:

- API key validation.
- Request processing.
- Rate-limit enforcement.
- HTTP response generation.
- Performance monitoring.

### 3.3 MySQL Database

MySQL stores API key information.

Responsibilities:

- Store API key hashes.
- Validate incoming API keys.
- Retrieve associated API key information.

Raw API keys are not used as database lookup values; their hashes are used for validation.

### 3.4 Redis

Redis maintains shared rate-limiting state across all backend instances.

Responsibilities:

- Store token bucket information.
- Maintain available tokens.
- Track refill timestamps.
- Support atomic rate-limit operations.

A Lua script executes the Token Bucket operation atomically in Redis.

This prevents multiple backend instances from independently modifying the same bucket state.

## 4. Request Flow

1. Client sends an API request with an API key.
2. NGINX receives the request.
3. NGINX forwards the request to a backend instance.
4. Spring Boot validates the API key using MySQL.
5. The backend executes the Token Bucket Lua script in Redis.
6. Redis calculates token refill and checks token availability.
7. If a token is available, one token is consumed.
8. If the request is allowed, the API returns HTTP 200.
9. If the rate limit is exceeded, the API returns HTTP 429.

## 5. Token Bucket Algorithm

The system uses the Token Bucket algorithm.

Configuration:

- Bucket capacity: 20 tokens.
- Refill rate: 100 tokens per minute.

The algorithm:

1. Each API key has an associated token bucket.
2. Tokens are refilled according to elapsed time.
3. The bucket cannot exceed its configured capacity.
4. Each allowed request consumes one token.
5. Requests without available tokens are rejected.

Redis Lua scripting ensures that token refill and consumption happen atomically.

## 6. Failure Handling

### Redis Failure

If Redis becomes unavailable, the application returns HTTP 503 Service Unavailable.

The system follows a fail-closed approach instead of allowing requests without rate-limit validation.

Redis recovery was tested successfully without restarting the backend instances.

### Backend Instance Failure

The application runs three independent backend instances behind NGINX.

During testing, one backend instance was stopped while the other two remained active.

All 10 subsequent test requests returned HTTP 200.

This demonstrated continued request handling with the remaining instances.

## 7. Monitoring

Spring Boot Actuator provides application monitoring endpoints.

Exposed monitoring capabilities include:

- Application health.
- JVM metrics.
- CPU metrics.
- Memory metrics.
- HTTP request metrics.
- Connection pool metrics.

Custom request timing logs and NGINX access logs help analyze request latency and backend distribution.

## 8. Scalability

The architecture supports horizontal scaling by running multiple Spring Boot instances behind NGINX.

Redis provides shared rate-limit state, allowing requests handled by different backend instances to use the same token bucket.

The design targets 100 million API requests per minute.

However, the current local implementation has been benchmarked only at local test loads. Production-scale capacity would require distributed deployment, infrastructure scaling, and further load testing.