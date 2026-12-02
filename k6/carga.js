// T-095: prueba de carga ligera. 10 usuarios virtuales por 2 minutos sobre consultas de lectura del uso diario.
// Criterio del plan: p95 < 1,5 s (sin contar el arranque en frío) y menos de 1 % de errores.
// Uso (Docker, sin instalar k6):
//   MSYS_NO_PATHCONV=1 docker run --rm -i -v "$(pwd -W)/k6:/scripts" \
//     -e BASE_URL=https://trazaport.onrender.com -e EMAIL=... -e PASSWORD=... \
//     grafana/k6 run --summary-export=/scripts/resultado-k6.json /scripts/carga.js
import http from 'k6/http';
import { check, sleep } from 'k6';

export const options = {
  setupTimeout: '180s',
  vus: 10,
  duration: '2m',
  thresholds: {
    http_req_duration: ['p(95)<1500'],
    http_req_failed: ['rate<0.01'],
    checks: ['rate>0.99'],
  },
};

const BASE = __ENV.BASE_URL || 'http://localhost:8080';
const JSON_H = { 'Content-Type': 'application/json' };

// Solo se cuentan como fallo las respuestas que no son 200 (un 401/403/404 es error de la prueba).
http.setResponseCallback(http.expectedStatuses(200));

// Se entra UNA vez (el limitador permite 10 logins por minuto por IP) y el token se comparte con todos los VU.
// Antes de medir se despierta el servicio: el arranque en frío de Render no cuenta para el criterio.
export function setup() {
  for (let i = 0; i < 3; i++) {
    http.get(`${BASE}/api/v1/health`, { timeout: '90s' });
    sleep(2);
  }
  const r = http.post(`${BASE}/api/v1/auth/login`,
    JSON.stringify({ email: __ENV.EMAIL, password: __ENV.PASSWORD }),
    { headers: JSON_H, timeout: '90s', responseCallback: http.expectedStatuses(200) });
  if (!check(r, { 'login 200': (x) => x.status === 200 })) {
    throw new Error('No se pudo iniciar sesión: revisa EMAIL y PASSWORD (usa un usuario JEFE_OPERACIONES).');
  }
  return { token: r.json('accessToken') };
}

export default function (data) {
  const h = { headers: { Authorization: `Bearer ${data.token}` } };

  const ing = http.get(`${BASE}/api/v1/ingresos-esperados`, h);
  check(ing, { 'ingresos-esperados 200': (r) => r.status === 200 });

  const sub = http.get(`${BASE}/api/v1/reportes/subastables`, h);
  check(sub, { 'subastables 200': (r) => r.status === 200 });

  const faltantes = http.get(`${BASE}/api/v1/reportes/faltantes-sobrantes`, h);
  check(faltantes, { 'faltantes-sobrantes 200': (r) => r.status === 200 });

  sleep(1);
}
