// T-095: prueba de carga ligera. 10 usuarios virtuales por 2 minutos: búsqueda de inventario y consulta de ubicaciones.
// Uso:  k6 run -e BASE_URL=http://localhost:8080 -e EMAIL=op@demo.cl -e PASSWORD='...' k6/carga.js
// Criterio de aceptación: p95 < 1,5 s y menos de 1 % de errores.
import http from 'k6/http';
import { check, sleep } from 'k6';

export const options = {
  vus: 10,
  duration: '2m',
  thresholds: {
    http_req_duration: ['p(95)<1500'],
    http_req_failed: ['rate<0.01'],
  },
};

const BASE = __ENV.BASE_URL || 'http://localhost:8080';

// El limitador permite 10 logins por minuto por IP: se entra UNA vez y el token se comparte con todos los VU.
export function setup() {
  const r = http.post(`${BASE}/api/v1/auth/login`,
    JSON.stringify({ email: __ENV.EMAIL, password: __ENV.PASSWORD }),
    { headers: { 'Content-Type': 'application/json' } });
  check(r, { 'login 200': (x) => x.status === 200 });
  return { token: r.json('accessToken') };
}

export default function (data) {
  const h = { headers: { Authorization: `Bearer ${data.token}` } };

  const inv = http.get(`${BASE}/api/v1/unidades?size=20`, h);
  check(inv, { 'inventario 200': (r) => r.status === 200 });

  const ubi = http.get(`${BASE}/api/v1/ubicaciones?size=50`, h);
  check(ubi, { 'ubicaciones 200': (r) => r.status === 200 });

  const rep = http.get(`${BASE}/api/v1/reportes/permanencia`, h);
  check(rep, { 'reporte 200 o 403': (r) => r.status === 200 || r.status === 403 });

  sleep(1);
}
