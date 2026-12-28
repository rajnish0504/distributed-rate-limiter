# Distributed Rate Limiter

A distributed API rate-limiting system built with Java 17 and Spring Boot to control incoming API traffic across multiple backend instances.

The system implements the Token Bucket algorithm with Redis-based shared state, NGINX load balancing, and MySQL-based API key authentication.

## Architecture

```text
                  API Client
                      |
                      v
               NGINX Load Balancer
                   Port 8088
                      |
          +-----------+-----------+
          |           |           |
          v           v           v
       Backend 1  Backend 2  Backend 3
        :8081      :8082      :8083
          |           |           |
          +-----------+-----------+
                      |
             +--------+--------+
             |                 |
             v                 v
           MySQL              Redis
         API Key Data     Token Bucket State
```

## Technology Stack

| Technology | Purpose |
|---|---|
| Java 17 | Backend development |
| Spring Boot | REST API development |
| MySQL | API key storage |
| Redis | Distributed rate-limit state |
| Lua | Atomic Token Bucket operations |
| NGINX | Load balancing |
| Docker | Containerized services |
| k6 | Load testing |

## Core Features

- API key-based authentication.
- Token Bucket rate-limiting algorithm.
- Configurable bucket capacity and refill rate.
- Shared rate-limit state using Redis.
- Atomic Redis Lua script execution.
- Three independent Spring Boot instances.
- NGINX round-robin load balancing.
- HTTP 429 responses for rate-limited requests.
- HTTP 503 responses when Redis is unavailable.
- Spring Boot Actuator monitoring.
- Custom performance logs.

## Rate Limit Configuration

Current configuration:

| Parameter | Value |
|---|---:|
| Bucket Capacity | 20 tokens |
| Refill Rate | 100 tokens/minute |
| Backend Instances | 3 |
| Load Balancer Port | 8088 |
| Redis Port | 6379 |

## Project Structure

```text
distributed-rate-limiter/
│
├── ai-chat-history/
├── backend/
│   └── rate-limiter/
├── docker/
├── docs/
│   ├── architecture.md
│   ├── design-decisions.md
│   └── requirements.md
├── load-tests/
├── nginx/
├── README.md
```

## Running the Project

### 1. Start Redis and NGINX

Start the configured Docker containers:

```powershell
docker start rate-limiter-redis
docker start rate-limiter-nginx
```

### 2. Configure Database Environment Variables

`application.properties` reads MySQL credentials from environment variables (`DB_URL`, `DB_USERNAME`, `DB_PASSWORD`). Set them in your PowerShell session before starting the backend instances:

```powershell
$env:DB_URL = "jdbc:mysql://localhost:3306/rate_limiter?createDatabaseIfNotExist=true"
$env:DB_USERNAME = "your_mysql_username"
$env:DB_PASSWORD = "your_mysql_password"
```

> Never commit real credentials or `.env` files to Git.

### 3. Start Backend Instances

Open three separate PowerShell terminals (with `DB_URL`, `DB_USERNAME`, and `DB_PASSWORD` set in each).

Navigate to:

```powershell
cd C:\SystemDesignTask\distributed-rate-limiter\backend\rate-limiter
```

Start each instance:

**Instance 1:**

```powershell
mvn spring-boot:run "-Dspring-boot.run.arguments=--server.port=8081"
```

**Instance 2:**

```powershell
mvn spring-boot:run "-Dspring-boot.run.arguments=--server.port=8082"
```

**Instance 3:**

```powershell
mvn spring-boot:run "-Dspring-boot.run.arguments=--server.port=8083"
```

Ensure MySQL is running before starting the instances.

## API Usage

### Test Endpoint

```http
GET /api/v1/test
```

Base URL:

```text
http://localhost:8088
```

Required Header:

```http
X-API-Key: YOUR_API_KEY
```

Example PowerShell request:

```powershell
$headers = @{
    "X-API-Key" = $env:API_KEY
}

Invoke-RestMethod `
    -Uri "http://localhost:8088/api/v1/test" `
    -Headers $headers
```

### Expected Responses

| HTTP Status | Description |
|---|---|
| 200 | Request allowed |
| 429 | Rate limit exceeded |
| 503 | Redis unavailable |

## Load Testing

Load testing was performed using k6 through the NGINX load balancer.

### Final Local Benchmark

| Metric | Result |
|---|---:|
| Total Requests | 22,080 |
| Average Throughput | 217.27 requests/sec |
| Average Latency | 14.17 ms |
| Median Latency | 8.08 ms |
| P90 Latency | 10.71 ms |
| P95 Latency | 12.51 ms |
| Maximum Latency | 60 seconds |
| Maximum Virtual Users | 99 |
| Timeout Failures | 2 |

Two requests timed out after 60 seconds and were recorded as HTTP 499 by NGINX. These failures are included in the benchmark results.

The measured throughput represents a local development benchmark, not verified production capacity.

### Run Load Test

From the project root:

```powershell
$env:BASE_URL = "http://localhost:8088"
k6 run .\load-tests\nginx-stress-test.js
```

Configure the required API key environment variable before running the test.

## Failure Testing

The following failure scenarios were tested:

| Scenario | Observed Result |
|---|---|
| Redis stopped | HTTP 503 |
| Redis restarted | HTTP 200 after recovery |
| Backend instance 8082 stopped | 10/10 requests successful |
| Remaining backend instances | Continued serving requests |
| Backend instance restarted | Successfully restarted |

These tests demonstrate basic failure handling and recovery in the local environment.

## Monitoring

Spring Boot Actuator exposes:

- Health endpoints.
- JVM memory metrics.
- CPU metrics.
- HTTP request metrics.
- Connection pool metrics.

NGINX access logs provide request latency and upstream server information.

## Documentation

Additional technical documentation:

- [System Architecture](docs/architecture.md)
- [Design Decisions](docs/design-decisions.md)
- [Requirements](docs/requirements.md)

## Scalability Goal

The system is designed with a target of 100 million API requests per minute.

The current implementation demonstrates distributed rate limiting, shared Redis state, horizontal application instances, and load balancing.

Achieving and validating the full target would require further distributed deployment, infrastructure scaling, and production-level benchmarking.

## Project Status

Core implementation, local load testing, and basic failure testing completed.

Documentation and final project review in progress.