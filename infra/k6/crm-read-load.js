import http from 'k6/http';
import { check, sleep } from 'k6';

const BASE_URL = __ENV.BASE_URL || 'http://localhost:8080';

export const options = {
  scenarios: {
    authenticated_crm_reads: {
      executor: 'constant-vus',
      vus: Number(__ENV.VUS || 4),
      duration: __ENV.DURATION || '30s',
      gracefulStop: '5s',
    },
  },
  thresholds: {
    http_req_failed: ['rate<0.01'],
    http_req_duration: ['p(95)<750', 'p(99)<1500'],
    checks: ['rate>0.99'],
  },
};

export function setup() {
  const slug = `load-${Date.now().toString(36)}`;
  const registration = http.post(
    `${BASE_URL}/api/v1/auth/register-tenant`,
    JSON.stringify({
      tenantName: 'Tenantly k6 Load Test',
      tenantSlug: slug,
      adminFullName: 'Load Test Admin',
      adminEmail: `load-${slug}@example.test`,
      password: 'LocalLoadTest!234',
      planTier: 'PRO',
    }),
    { headers: { 'Content-Type': 'application/json' } },
  );
  check(registration, { 'load tenant registered': (response) => response.status === 201 });
  if (registration.status !== 201) throw new Error(`Tenant registration failed: ${registration.status}`);

  const accessToken = registration.json('accessToken');
  const headers = { Authorization: `Bearer ${accessToken}`, 'Content-Type': 'application/json' };
  const created = http.post(
    `${BASE_URL}/api/v1/accounts`,
    JSON.stringify({ name: 'Warm cache target', industry: 'Technology' }),
    { headers },
  );
  check(created, { 'warm account created': (response) => response.status === 201 });
  if (created.status !== 201) throw new Error(`Account creation failed: ${created.status}`);
  return { accessToken, accountId: created.json('id') };
}

export default function (data) {
  const headers = { Authorization: `Bearer ${data.accessToken}` };
  const responses = http.batch([
    ['GET', `${BASE_URL}/api/v1/accounts?pageSize=20`, null, { headers }],
    ['GET', `${BASE_URL}/api/v1/accounts/${data.accountId}`, null, { headers }],
  ]);
  check(responses[0], { 'account list returns 200': (response) => response.status === 200 });
  check(responses[1], { 'cached account detail returns 200': (response) => response.status === 200 });
  sleep(1);
}
