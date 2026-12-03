
import http from 'k6/http';
import { check, sleep, fail } from 'k6';
import { Rate, Trend, Counter } from 'k6/metrics';

const base = __ENV.QARYATI_TEST_URL || 'http://127.0.0.1:18132';
if (!/^http:\/\/127\.0\.0\.1:\d+$/.test(base)) throw new Error('Use an isolated loopback environment.');
const mode = __ENV.MODE || 'read';
const users = Number(__ENV.USERS || 8);
const latency = new Trend('measured_latency', true);
const failed = new Rate('measured_errors');
const requests = new Counter('measured_requests');
const MAX_PROJECT_USERS = 12;
if (!Number.isInteger(users) || users < 1 || users > MAX_PROJECT_USERS) throw new Error('Use 1 to 12 test accounts.');
export const options = {
    vus: users,
    duration: __ENV.DURATION || '15s',
    summaryTrendStats: ['avg', 'med', 'p(95)', 'p(99)'],
    thresholds: {measured_errors: ['rate==0']},
};
const api = base + '/api/v1';
const json = {'Content-Type': 'application/json'};
const idSource = '44444444-4444-4444-8444-444444444444';
let draft;
function login(email) {
    return http.post(api + '/auth/login', JSON.stringify({email, password: __ENV.TEST_PASSWORD}), {headers: json});
}
export function setup() {
    const catalog = http.get(api + '/geography/villages?page=0&size=8');
    if (catalog.status !== 200) fail('Published catalog unavailable');
    const villages = catalog.json().content;
    if (!Array.isArray(villages) || villages.length === 0) fail('The benchmark requires published test villages.');
    if (mode === 'read' || mode === 'login') return {villages};
    const emails = mode === 'excel' ? ['admin@example.test'] : Array.from({length: users}, (_, i) => 'editor' + (i + 1) + '@example.test');
    return {villages, tokens: emails.map(email => {
        const response = login(email);
        if (response.status !== 200) fail('Test login failed: ' + response.status);
        return response.json().accessToken;
    })};
}
function measure(res, expected, verify = () => true) {
    const ok = expected.includes(res.status) && verify(res);
    check(res, {'expected status and payload': () => ok});
    if (!ok && __ITER === 0) console.error('Unexpected status for ' + mode + ': ' + res.status);
    latency.add(res.timings.duration);
    failed.add(!ok);
    requests.add(1);
    return ok;
}
export default function (data) {
    if (mode === 'read') {
        const village = data.villages[__ITER % data.villages.length];
        const req = __ITER % 3 === 0 ? '/geography/villages?page=0&size=8' :
            __ITER % 3 === 1 ? '/geography/villages?name=' + encodeURIComponent(village.englishName) : '/geography/villages/' + village.id;
        measure(http.get(api + req), [200]);
    } else if (mode === 'write') {
        const village = data.villages[(__VU - 1) % data.villages.length];
        const body = {changes: [{operation: 'UPDATE', targetType: 'VILLAGE', targetId: village.id, fieldName: 'englishName',
            newValue: 'Load test ' + __VU + ' / ' + __ITER, citations: [{sourceId: idSource}]}]};
        if (draft) Object.assign(body, {requestId: draft.requestId, expectedVersion: draft.version});
        const response = http.patch(api + '/editor/villages/' + village.id, JSON.stringify(body),
            {headers: {...json, Authorization: 'Bearer ' + data.tokens[__VU - 1]}});
        if (measure(response, draft ? [200] : [201], r => typeof r.json().version === 'number')) draft = response.json();
    } else if (mode === 'login') {
        measure(login('editor' + __VU + '@example.test'), [200], r => r.json().role === 'EDITOR');
    } else if (mode === 'excel') {
        const response = http.get(api + '/audit-logs/export?format=xlsx&action=STAFF_USER_UPDATED',
            {headers: {Authorization: 'Bearer ' + data.tokens[0]}, responseType: 'binary'});
        measure(response, [200], r => r.headers['Content-Type'].includes('spreadsheetml') && r.body.byteLength > 1000);
    } else fail('Unknown scenario');
    if (mode !== 'excel') sleep(mode === 'login' ? 1 : 0.1);
}
export function handleSummary(data) {
    if (!data.metrics.measured_latency) return {stdout: 'No benchmark requests were recorded. See setup errors above.\n'};
    const duration = data.metrics.measured_latency.values;
    const errors = data.metrics.measured_errors.values;
    const req = data.metrics.measured_requests.values;
    const result = {mode, users, requests: req.count, throughput: req.rate, averageMs: duration.avg, p95Ms: duration['p(95)'], errorRate: errors.rate};
    return {stdout: JSON.stringify(result) + '\n', [__ENV.RESULT_PATH || 'k6-summary.json']: JSON.stringify(result, null, 2)};
}
