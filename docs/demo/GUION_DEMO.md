# Guion de demostración (5 minutos) — T-101

**Datos:** los que carga `node scripts/seed-demo.mjs` (clave de todos los usuarios demo: `Demo-Trazaport-2026`, salvo que hayas puesto otra en `DEMO_PASSWORD`).
**Carga protagonista:** `HBL-DEMO-0001` (Importadora Pacífico, 20 bultos / 2.400 kg declarados, sin recibir).
**Preparación:** 5 pestañas o 2 navegadores (uno normal y uno privado) con las sesiones ya iniciadas: `operador`, `documental`, `jefe`, `cliente1`. Una pestaña por usuario evita cerrar y abrir sesión en vivo.
> Los nombres de menú son los de tu aplicación; si alguno difiere, ajústalo en este archivo una vez y listo.

| Min | Quién | Qué haces | Qué debe verse | Qué decir (idea) |
|---|---|---|---|---|
| 0:00 | operador | **Recepciones → Nueva**. Documento `HBL-DEMO-0001`. Patente `ABCD12`, conductor "Juan Pérez". Tipo de peso *Documental*, peso **2.160 kg** (proporcional a lo declarado) y **Bultos recibidos: 18**. En *Observaciones* escribe "Faltan 2 bultos" (un faltante exige observaciones). Agrega 2 unidades PALLET de **9 bultos** y 1.080 kg cada una. Confirmar. | Comprobante con número correlativo. Aviso/incidencia de **faltante: 2 bultos** frente a lo declarado (20). Dos códigos cortos de unidad. | "El faltante no se oculta: queda como incidencia y la recepción es atómica." |
| 1:15 | operador | **Inventario → Movimiento**. Escanea (o escribe) el código del primer pallet y elige una ubicación de la zona A. | Unidad en estado *Ubicada*; en su historial aparece el evento de ubicación. | "El código lleva un dígito verificador: un error de tipeo se rechaza sin consultar la base." |
| 2:00 | documental | **Despachos → Nuevo**: cliente Importadora Pacífico, agrega el pallet ubicado (9 bultos). Solicitar → **Validar**. | Despacho **BLOQUEADO** con el motivo *sin autorización de retiro* (puede sumar el motivo de estado aduanero). | "El sistema no deja salir carga que no está autorizada; muestra *todos* los motivos juntos." |
| 3:00 | documental → jefe | documental: abre el HOUSE `HBL-DEMO-0001` → **Registrar autorización** (ref. `AUT-DEMO-1`, fecha de ayer). Luego **jefe**: abre el mismo documento → **Confirmar autorización**. | Documento con autorización confirmada; el unidad pasa a *Liberada*. | "Doble control: quien registra no puede confirmar (RN-12). Si lo intenta el mismo usuario, el sistema lo rechaza." |
| 3:45 | documental | Vuelve al despacho bloqueado → **Validar** otra vez. | Despacho **VALIDADO**; unidad *Preparada*. | "Corregida la causa, el mismo despacho se valida." |
| 4:15 | operador | **Despachos →** el despacho → **Ejecutar**. Patente `WXYZ99`, conductor "Pedro Soto". Escanea el código exacto del pallet. | Despacho **EJECUTADO**; unidad *Despachada*. | "Se escanea el código exacto: no se puede despachar otra unidad por error." |
| 4:40 | cliente1 | En su pestaña: **Inventario** y el historial de la unidad. | Ve la unidad y su historial completo (ingreso → ubicación → liberación → preparación → despacho). No ve `HBL-DEMO-0002`. | "Cada cliente ve solo lo suyo." |

## Si algo sale mal
- *API lenta al empezar:* `./scripts/calentar-api.sh` antes de entrar (ver checklist).
- *Se te cae un paso:* usa `HBL-DEMO-0003` como carga de repuesto, mismo recorrido.
- *Para repetir la demo desde cero:* base vacía + `node scripts/seed-demo.mjs` (1–2 min).

## Ensayo
Hazlo **dos veces completas con cronómetro** el día anterior. El objetivo es terminar en ≤ 5:00 sin improvisar. Anota abajo los tiempos reales:

| Ensayo | Fecha | Tiempo | Ajustes |
|---|---|---|---|
| 1 | | | |
| 2 | | | |
