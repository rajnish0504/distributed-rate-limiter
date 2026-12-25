import http from 'k6/http';
import { check, sleep } from 'k6';

export const options = {
    vus: 1,
    iterations: 5,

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

    check(response, {
        'Status is 200': (r) => r.status === 200,
        'Rate limit header exists': (r) =>
            Object.keys(r.headers).some(
                key => key.toLowerCase() === 'x-ratelimit-remaining'
            ),
    });
}