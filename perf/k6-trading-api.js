// Test de charge de l'API avec k6 (https://k6.io).
//   k6 run perf/k6-trading-api.js
//   k6 run -e BASE_URL=http://localhost:8080 -e VUS=50 -e DURATION=60s perf/k6-trading-api.js
//
// Chaque utilisateur virtuel lit la liste des comptes, lit les trades d'un compte et
// ajoute un petit trade GAGNANT, pour ne jamais déclencher la règle de risque (409).
import http from 'k6/http';
import encoding from 'k6/encoding';
import { check, sleep } from 'k6';

const BASE_URL = __ENV.BASE_URL || 'http://localhost:8080';
const USERNAME = __ENV.K6_USER || 'k6-perf';
const PASSWORD = __ENV.K6_PASSWORD || 'k6-perf-password';
const AUTH = 'Basic ' + encoding.b64encode(USERNAME + ':' + PASSWORD);

export const options = {
  stages: [
    { duration: '10s', target: Number(__ENV.VUS || 20) },
    { duration: __ENV.DURATION || '30s', target: Number(__ENV.VUS || 20) },
    { duration: '10s', target: 0 },
  ],
  thresholds: {
    http_req_failed: ['rate<0.01'],      // moins de 1 % d'erreurs
    http_req_duration: ['p(95)<500'],    // 95 % des requêtes sous 500 ms
  },
};

const json = { 'Content-Type': 'application/json' };
const authed = { headers: { ...json, Authorization: AUTH } };

export function setup() {
  // 409 si l'utilisateur existe déjà : sans importance.
  http.post(`${BASE_URL}/api/auth/register`, JSON.stringify({ username: USERNAME, password: PASSWORD }), { headers: json });
  const res = http.post(`${BASE_URL}/api/accounts`,
    JSON.stringify({ name: 'k6 perf', initialCapital: 100000 }), authed);
  check(res, { 'compte créé': (r) => r.status === 201 });
  return { accountId: res.json('id') };
}

export default function (data) {
  const list = http.get(`${BASE_URL}/api/accounts`, authed);
  check(list, { 'GET /api/accounts = 200': (r) => r.status === 200 });

  const trades = http.get(`${BASE_URL}/api/accounts/${data.accountId}/trades`, authed);
  check(trades, { 'GET trades du compte = 200': (r) => r.status === 200 });

  const created = http.post(`${BASE_URL}/api/trades`, JSON.stringify({
    instrument: 'XAUUSD', direction: 'BUY', profitLoss: 1.5, accountId: data.accountId,
  }), authed);
  check(created, { 'POST /api/trades = 201': (r) => r.status === 201 });

  sleep(0.2);
}

export function teardown(data) {
  http.del(`${BASE_URL}/api/accounts/${data.accountId}`, null, authed);
}
