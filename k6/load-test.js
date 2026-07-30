import http from 'k6/http';
import { check, sleep } from 'k6';

export const options = {
  stages: [
    { duration: '5s', target: 50 },   // Ramp-up para 50 VUs
    { duration: '15s', target: 200 }, // Carga alta: 200 VUs em paralelo
    { duration: '5s', target: 0 },    // Ramp-down
  ],
  thresholds: {
    http_req_failed: ['rate<0.05'], // Falhas não tratadas abaixo de 5%
    http_req_duration: ['p(95)<2000'], // 95% das agregação de 50 parceiros abaixo de 2s
  },
};

const BASE_URL = __ENV.BASE_URL || 'http://localhost:8081';

export default function () {
  const userId = `USER-${Math.floor(Math.random() * 100000)}`;
  const url = `${BASE_URL}/api/v1/aggregator/dashboard/${userId}?timeoutMs=2000`;

  const params = {
    headers: {
      'Content-Type': 'application/json',
    },
  };

  const res = http.get(url, params);

  check(res, {
    'Status 200 OK': (r) => r.status === 200,
    'Respondeu dentro do SLA': (r) => r.timings.duration < 2500,
    'Agregou 50 parceiros': (r) => {
      try {
        const body = JSON.parse(r.body);
        return body.totalServicesQueried === 50;
      } catch (e) {
        return false;
      }
    },
  });

  sleep(0.1);
}
