import http from 'k6/http';
import { check } from 'k6';
import { Counter } from 'k6/metrics';

// ============================================================
// Test Configuration (easy to adjust)
// ============================================================
const BASE_URL = __ENV.BASE_URL || 'http://localhost:8080';
const TEST_ENDPOINT = `${BASE_URL}/api/v1/test`;
const API_KEY = __ENV.API_KEY;

// Treat both 200 (allowed) and 429 (rate-limited) as expected HTTP statuses
// so k6's built-in http_req_failed metric only flags real errors (e.g., 401, 500, 503).
http.setResponseCallback(http.expectedStatuses(200, 429));

export const options = {
  scenarios: {
    concurrent_burst: {
      executor: 'per-vu-iterations',
      vus: 10,
      iterations: 100,
      maxDuration: '1m'
    }
  },
  thresholds: {
    // No unexpected HTTP errors (401, 500, 503, network errors)
    http_req_failed: ['rate==0'],
    // All responses should pass our structural checks
    checks: ['rate==1.0'],
  },
};

// ============================================================
// Custom Counters for Rate Limiter Outcomes
// (Total requests, duration, and RPS are tracked automatically by k6's
//  built-in http_reqs and http_req_duration metrics.)
// ============================================================
const allowedRequests = new Counter('allowed_requests_200');
const rateLimitedRequests = new Counter('rate_limited_requests_429');
const unexpectedResponses = new Counter('unexpected_responses');

// Runs once before the load test starts to fail fast if API_KEY is missing.
export function setup() {
  if (!API_KEY || API_KEY.trim() === '') {
    throw new Error(
      'Missing API_KEY environment variable. Run with: k6 run -e API_KEY=your_key load-tests/rate-limiter-test.js'
    );
  }
}

export default function () {
  const params = {
    headers: {
      'X-API-Key': API_KEY,
    },
  };

  const res = http.get(TEST_ENDPOINT, params);

  if (res.status === 200) {
    allowedRequests.add(1);
  } else if (res.status === 429) {
    rateLimitedRequests.add(1);
  } else {
    unexpectedResponses.add(1);
  }

  check(res, {
    'status is 200 or 429': (r) => r.status === 200 || r.status === 429,
    '200 includes X-RateLimit-Remaining': (r) =>
      r.status !== 200 || r.headers['X-Ratelimit-Remaining'] !== undefined || r.headers['X-RateLimit-Remaining'] !== undefined,
    '429 includes Retry-After': (r) =>
      r.status !== 429 || r.headers['Retry-After'] !== undefined,
  });
}
