#!/usr/bin/env node
// T-100: datos de demostración. TODO es ficticio (RUT inventados, empresas inventadas).
// Usa la API real, así que respeta todas las reglas de negocio y deja auditoría.
//
//   ADMIN_EMAIL=... ADMIN_PASSWORD=... node scripts/seed-demo.mjs
//   Opcionales: BASE_URL (def. http://localhost:8080), DEMO_PASSWORD (clave de los usuarios demo)
//
// Pensado para una base VACÍA (solo con el administrador inicial). Si ya se cargó, avisa y se detiene.
const BASE = (process.env.BASE_URL || 'http://localhost:8080').replace(/\/$/, '');
const ADMIN_EMAIL = process.env.ADMIN_EMAIL;
const ADMIN_PASSWORD = process.env.ADMIN_PASSWORD;
const DEMO_PASSWORD = process.env.DEMO_PASSWORD || 'Demo-Trazaport-2026';
if (!ADMIN_EMAIL || !ADMIN_PASSWORD) {
  console.error('Define ADMIN_EMAIL y ADMIN_PASSWORD (el administrador inicial del backend).');
  process.exit(1);
}

async function api(metodo, ruta, token, cuerpo, cabeceras = {}) {
  const r = await fetch(BASE + '/api/v1' + ruta, {
    method: metodo,
    headers: { 'Content-Type': 'application/json', ...(token ? { Authorization: `Bearer ${token}` } : {}), ...cabeceras },
    body: cuerpo === undefined ? undefined : JSON.stringify(cuerpo),
  });
  const texto = await r.text();
  let json = null;
  try { json = texto ? JSON.parse(texto) : null; } catch { /* sin cuerpo JSON */ }
  return { ok: r.ok, status: r.status, json, texto };
}
function exige(r, paso) {
  if (!r.ok) {
    console.error(`\n✗ Falló: ${paso} (HTTP ${r.status})\n  ${r.json?.detail ?? r.texto}`);
    if (r.status === 409 || r.status === 422) {
      console.error('  Si el seed ya se había cargado, usa una base vacía (docker compose down -v && up) y reintenta.');
    }
    process.exit(1);
  }
  return r.json;
}
async function login(email, password) {
  const r = await api('POST', '/auth/login', null, { email, password });
  return exige(r, `login de ${email}`).accessToken;
}
const ok = (m) => console.log('  ✓ ' + m);

// ---- utilidades de datos ficticios ----
function dvRut(cuerpo) {
  let suma = 0, f = 2;
  for (const d of [...String(cuerpo)].reverse()) { suma += Number(d) * f; f = f === 7 ? 2 : f + 1; }
  const r = 11 - (suma % 11);
  return r === 11 ? '0' : r === 10 ? 'K' : String(r);
}
const rut = (n) => `${n}-${dvRut(n)}`;
function dvContenedor(p10) { // ISO 6346: letras A=10, B=12… (se saltan los múltiplos de 11); ponderación 2^i
  const valores = [...p10].map((c) => {
    if (/[0-9]/.test(c)) return Number(c);
    let v = 10;
    for (let k = 65; k < c.charCodeAt(0); k++) { v++; if (v % 11 === 0) v++; }
    return v;
  });
  return (valores.reduce((a, x, i) => a + x * 2 ** i, 0) % 11) % 10;
}
const contenedor = (prefijo, serie) => `${prefijo}${serie}${dvContenedor(prefijo + serie)}`;

console.log(`\nTrazaPort · carga de datos de demostración en ${BASE}\n`);

// 1) Administrador y usuarios -------------------------------------------------
console.log('1) Usuarios y clientes');
const admin = await login(ADMIN_EMAIL, ADMIN_PASSWORD);

const clientesDef = [
  { rut: rut(76000011), razonSocial: 'Importadora Pacífico Demo Ltda.', tipo: 'IMPORTADOR' },
  { rut: rut(76000022), razonSocial: 'Comercial Andes Demo SpA', tipo: 'IMPORTADOR' },
  { rut: rut(76000033), razonSocial: 'Agrícola del Sur Demo S.A.', tipo: 'EXPORTADOR' },
];
const clientes = [];
for (const c of clientesDef) {
  const r = await api('POST', '/clientes', admin, { ...c, emailContacto: null });
  clientes.push(exige(r, `crear cliente ${c.razonSocial}`));
  ok(`cliente ${c.razonSocial}  (RUT ${c.rut})`);
}

const usuariosDef = [
  ['jefe', 'JEFE_OPERACIONES', 'Julia Jefa (demo)', null],
  ['documental', 'ENCARGADO_DOCUMENTAL', 'Daniel Documental (demo)', null],
  ['inventario', 'ENCARGADO_INVENTARIO', 'Inés Inventario (demo)', null],
  ['operador', 'OPERADOR', 'Oscar Operador (demo)', null],
  ['porteria', 'PORTERIA', 'Patricio Portería (demo)', null],
  ['cliente1', 'CLIENTE', 'Cliente Pacífico (demo)', clientes[0].id],
  ['cliente2', 'CLIENTE', 'Cliente Andes (demo)', clientes[1].id],
];
for (const [alias, rol, nombre, clienteId] of usuariosDef) {
  const r = await api('POST', '/usuarios', admin,
    { email: `${alias}@demo.trazaport.cl`, nombreCompleto: nombre, rol, clienteId, password: DEMO_PASSWORD });
  if (r.status === 409) { ok(`${alias}@demo.trazaport.cl  ya existía: se conserva tal como está`); continue; }
  exige(r, `crear usuario ${alias}`);
  ok(`${alias}@demo.trazaport.cl  (${rol})`);
}

// 2) Ubicaciones ------------------------------------------------------------------
console.log('\n2) Ubicaciones');
const zonas = [
  { tipoZona: 'NORMAL', zona: 'A', filaDesde: 1, filaHasta: 2, posicionDesde: 1, posicionHasta: 5, nivelDesde: 1, nivelHasta: 1, capacidad: 30 },
  { tipoZona: 'INSPECCION', zona: 'B', filaDesde: 1, filaHasta: 1, posicionDesde: 1, posicionHasta: 2, nivelDesde: 1, nivelHasta: 1, capacidad: 20 },
  { tipoZona: 'RETENIDA', zona: 'R', filaDesde: 1, filaHasta: 1, posicionDesde: 1, posicionHasta: 1, nivelDesde: 1, nivelHasta: 1, capacidad: 20 },
  { tipoZona: 'DESPACHO', zona: 'D', filaDesde: 1, filaHasta: 1, posicionDesde: 1, posicionHasta: 2, nivelDesde: 1, nivelHasta: 1, capacidad: 40 },
];
for (const z of zonas) {
  exige(await api('POST', '/ubicaciones/generar', admin, z), `generar zona ${z.zona}`);
  ok(`zona ${z.zona} (${z.tipoZona})`);
}

// 3) Documentos y contenedores ---------------------------------------------------------
console.log('\n3) Documentos (1 MASTER con 3 HOUSE) y 2 contenedores');
const doc = await login('documental@demo.trazaport.cl', DEMO_PASSWORD);
const houses = [
  { numero: 'HBL-DEMO-0001', clienteId: clientes[0].id, bultosDeclarados: 20, pesoDeclaradoKg: 2400, volumenDeclaradoM3: 18.5, valorCifUsd: 15000 },
  { numero: 'HBL-DEMO-0002', clienteId: clientes[1].id, bultosDeclarados: 15, pesoDeclaradoKg: 1800, volumenDeclaradoM3: 12.0, valorCifUsd: 9800 },
  { numero: 'HBL-DEMO-0003', clienteId: clientes[2].id, bultosDeclarados: 10, pesoDeclaradoKg: 900, volumenDeclaradoM3: 7.2, valorCifUsd: 4300 },
];
const cons = exige(await api('POST', '/documentos/consolidado', doc, {
  master: {
    numero: 'MBL-DEMO-0001', tipo: 'MASTER', documentoPadreId: null, clienteId: clientes[0].id,
    naviera: 'Naviera Demo', naveViaje: 'NAVE DEMO 001E', tipoOperacion: 'IMPORTACION',
    bultosDeclarados: 45, pesoDeclaradoKg: 5100, volumenDeclaradoM3: 37.7, valorCifUsd: 29100,
  },
  houses,
}), 'crear MASTER con HOUSE');
const masterId = cons.documento.id;
const houseIds = Object.fromEntries(cons.hijos.map((h) => [h.numero, h.id]));
ok('MASTER MBL-DEMO-0001 con HBL-DEMO-0001/0002/0003');

const cont = [
  { numero: contenedor('DEMU', '123456'), tipoTamano: '40HC', sello: 'SELLO-DEMO-01' },
  { numero: contenedor('DEMU', '654321'), tipoTamano: '20DV', sello: 'SELLO-DEMO-02' },
];
for (const c of cont) {
  exige(await api('POST', '/contenedores', doc, { ...c, documentoId: masterId }), `crear contenedor ${c.numero}`);
  ok(`contenedor ${c.numero} (${c.tipoTamano})`);
}

// 4) Una recepción completa ya ubicada (HBL-DEMO-0002), para tener inventario que consultar ------------
console.log('\n4) Carga ya recibida y ubicada (HBL-DEMO-0002) para tener inventario');
const op = await login('operador@demo.trazaport.cl', DEMO_PASSWORD);
const rec = exige(await api('POST', '/recepciones', op, {
  documentoId: houseIds['HBL-DEMO-0002'], patenteCamion: 'DEMO12', nombreConductor: 'Conductor Demo',
  pesoRecibidoKg: 1800, tipoPeso: 'DOCUMENTAL', bultosRecibidos: 15,
  unidades: [1, 2, 3].map((i) => ({ descripcion: `Pallet demo ${i}`, tipo: 'PALLET', bultos: 5, pesoKg: 600, estadoFisico: 'SIN_DANOS' })),
}, { 'Idempotency-Key': crypto.randomUUID() }), 'recepción de HBL-DEMO-0002');
ok(`recepción ${rec.comprobante?.numero ?? ''} con 3 pallets`);

const ubis = await api('GET', '/ubicaciones?size=100', op);
const lista = Array.isArray(ubis.json) ? ubis.json : ubis.json?.content ?? [];
const destinos = lista.filter((u) => u.zona === 'A');
if (destinos.length < 3) { console.error('✗ No pude leer las ubicaciones de la zona A.'); process.exit(1); }
for (const [i, u] of rec.unidades.entries()) {
  const det = exige(await api('GET', `/unidades/${u.id}`, op), 'leer unidad');
  exige(await api('POST', '/movimientos', op,
    { unidadId: u.id, ubicacionDestinoId: destinos[i].id, version: det.version }), `ubicar unidad ${u.codigo}`);
  ok(`${u.codigo} → ${destinos[i].codigo}`);
}

// ---- resumen ----
console.log(`
══════════════════════════════════════════════════════════════
 Listo. Usuarios de demostración (clave: ${DEMO_PASSWORD})
   admin       ${ADMIN_EMAIL}  (la tuya)
   jefe        jefe@demo.trazaport.cl           Jefe de operaciones
   documental  documental@demo.trazaport.cl     Encargado documental
   inventario  inventario@demo.trazaport.cl     Encargado de inventario
   operador    operador@demo.trazaport.cl       Operador
   porteria    porteria@demo.trazaport.cl       Portería
   cliente1    cliente1@demo.trazaport.cl       Importadora Pacífico (HBL-DEMO-0001)
   cliente2    cliente2@demo.trazaport.cl       Comercial Andes     (HBL-DEMO-0002)

 Carga lista para la demo en vivo: HBL-DEMO-0001 (20 bultos declarados, sin recibir)
 Carga ya en bodega:                HBL-DEMO-0002 (3 pallets ubicados en zona A)
 Carga de repuesto / ensayo:        HBL-DEMO-0003
 Guion: docs/demo/GUION_DEMO.md
══════════════════════════════════════════════════════════════`);
