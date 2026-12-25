import http from 'k6/http';
import { check, sleep } from 'k6';
import { Counter } from 'k6/metrics';

const allowed = new Counter('allowed_requests_200');
const rejected = new Counter('rate_limited_requests_429');

http.setResponseCallback(http.expectedStatuses(200, 429));

export const options = {
    scenarios: {
        spike_test: {
            executor: 'ramping-vus',
            startVUs: 10,

            stages: [
                { duration: '15s', target: 10 },
                { duration: '2s', target: 100 },
                { duration: '20s', target: 100 },
                { duration: '2s', target: 10 },
                { duration: '15s', target: 10 },
            ],

            gracefulRampDown: '5s',
        },
    },

    thresholds: {
        checks: ['rate==1.0'],
        http_req_failed: ['rate==0'],
    },
};

export function setup() {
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
    } else if (response.status === 429) {
        rejected.add(1);
    }

    check(response, {
        'Status is 200 or 429': (r) =>
            r.status === 200 || r.status === 429,
    });

    sleep(0.1);
}