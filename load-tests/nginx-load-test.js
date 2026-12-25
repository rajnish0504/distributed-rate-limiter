import http from 'k6/http';
import { check, sleep } from 'k6';
import { Counter } from 'k6/metrics';

const allowed = new Counter('allowed_requests_200');
const rejected = new Counter('rate_limited_requests_429');

// HTTP 429 is an expected rate-limiter response.
http.setResponseCallback(http.expectedStatuses(200, 429));

export const options = {
    scenarios: {
        normal_load: {
            executor: 'constant-vus',
            vus: 20,
            duration: '30s',
        },
    },

    thresholds: {
        checks: ['rate==1.0'],
        http_req_failed: ['rate==0'],
    },
};

export function setup() {
    // Allow the token bucket to refill before testing.
    sleep(13);
}

export default function () {
    const apiKey = __ENV.API_KEY;

    if (!apiKey) {
        throw new Error('API_KEY is missing');
    }

    const response = http.get(
        'http://localhost:8088/api/v1/test',
        {
            headers: {
                'X-API-Key': apiKey,
            },
        }
    );

    if (response.status === 200) {
        allowed.add(1);

        check(response, {
            '200 includes rate limit header': (r) =>
                Object.keys(r.headers).some(
                    key => key.toLowerCase() === 'x-ratelimit-remaining'
                ),
        });

    } else if (response.status === 429) {
        rejected.add(1);

        check(response, {
            '429 includes Retry-After': (r) =>
                Object.keys(r.headers).some(
                    key => key.toLowerCase() === 'retry-after'
                ),
        });
    }

    check(response, {
        'Status is 200 or 429': (r) =>
            r.status === 200 || r.status === 429,
    });

    sleep(0.1);
}