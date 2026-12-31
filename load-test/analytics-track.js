
import http from 'k6/http';
import { check } from 'k6';
import exec from 'k6/execution';

// 테스트 대상: 운영 서버 접근 방지를 위해 로컬 주소 고정
const BASE_URL = 'http://127.0.0.1:8080';

const RATE = Number(__ENV.RATE || 5);
const DURATION = __ENV.DURATION || '60s';

export const options = {
    scenarios: {
        analytics_track: {
            executor: 'constant-arrival-rate',
            rate: RATE,
            timeUnit: '1s',
            duration: DURATION,
            preAllocatedVUs: 100,
            maxVUs: 100,
        },
    },

    summaryTrendStats: [
        'avg', 'min', 'med', 'max',
        'p(90)', 'p(95)', 'p(99)',
    ],

    thresholds: {
        'http_req_duration{api:track}': ['p(95)<1000'],
        'http_req_failed{api:track}': ['rate==0'],
        checks: ['rate==1'],
        dropped_iterations: ['count==0'],
    },
};

// 테스트 시작 전 CSRF 토큰 발급
export function setup() {
    const response = http.get(
        `${BASE_URL}/api/auth/csrf`,
        { redirects: 0 }
    );

    if (response.status !== 200) {
        throw new Error(`CSRF 발급 실패: ${response.status}`);
    }

    const token = response.json('data.token');
    const cookie = response.cookies['XSRF-TOKEN']?.[0]?.value;

    if (!token || !cookie) {
        throw new Error('CSRF 토큰 또는 쿠키 없음');
    }

    return {
        token: token,
        cookie: cookie,
        visitorCookie: response.cookies['VISITOR_ID']?.[0]?.value,
        runId: Date.now().toString(),
    };
}

// 실제 부하 테스트
export default function (data) {
    const visitorUuid =
        `perf-k6-${data.runId}-${exec.scenario.iterationInTest}`;

    const payload = JSON.stringify({
        boothId: 1,
        actionType: 'BOOTH_VIEW',
        visitorUuid: visitorUuid,
        deviceType: 'DESKTOP',
    });

    const cookies = {
        'XSRF-TOKEN': data.cookie,
    };

    if (data.visitorCookie) {
        cookies['VISITOR_ID'] = data.visitorCookie;
    }

    const response = http.post(
        `${BASE_URL}/api/analytics/events/1/track`,
        payload,
        {
            headers: {
                'Content-Type': 'application/json',
                'X-XSRF-TOKEN': data.token,
            },
            cookies: cookies,
            tags: {
                api: 'track',
            },
            redirects: 0,
        }
    );

    check(response, {
        'status is 200': (r) => r.status === 200,
        'API success': (r) => {
            try {
                return r.json('isSuccess') === true;
            } catch (_) {
                return false;
            }
        },
    });
}
