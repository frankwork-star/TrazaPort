# Manual de usuario breve

TrazaPort registra el recorrido de la carga en un depósito aduanero: recepción, ubicación, movimientos y despacho, con historial de cada unidad.
Ingresa con tu correo y contraseña. Lo que ves depende de tu rol.

## Roles y qué puede hacer cada uno
| Rol | Puede |
|---|---|
| Administrador | Usuarios, clientes, ubicaciones, auditoría, reportes. |
| Jefe de operaciones | Clientes, ubicaciones, confirmar autorizaciones de retiro, validar/cancelar despachos, reportes. |
| Encargado documental | Documentos (MASTER/HOUSE), contenedores, registrar autorización de retiro, validar despachos, aclarar sobrantes. |
| Encargado de inventario | Consultar inventario, historial y reportes de permanencia. |
| Operador | Registrar recepciones, mover unidades, ejecutar despachos, consultar. |
| Portería | Consultar documentos. |
| Cliente | Ver solo su propia carga y despachos; solicitar despachos. |

## Tareas frecuentes
**Recibir carga.** *Recepciones → Nueva*: elige el documento HOUSE, completa camión y conductor, indica peso y bultos recibidos y describe las unidades (pallet, caja, bulto). Los bultos de las unidades deben sumar los recibidos. Si hay diferencia con lo declarado, queda una incidencia. Al confirmar se emite el comprobante.

**Ubicar o mover.** *Inventario → Movimiento*: escanea o escribe el código de la unidad (el campo acepta lector de códigos) y elige la ubicación de destino. Si dos personas mueven la misma unidad a la vez, la segunda recibe un aviso de conflicto y debe recargar.

**Autorizar el retiro.** Dos pasos y dos personas: el encargado documental registra referencia y fecha; el jefe de operaciones confirma. No puede ser el mismo usuario.

**Despachar.** *Despachos → Nuevo*: cliente y unidades. *Validar*: si algo impide la salida (cliente distinto, estado, retención, falta de autorización, cantidad), el despacho queda **Bloqueado** y se listan todos los motivos. Corregido el motivo, vuelve a validar. El operador *ejecuta* escaneando el código exacto de cada unidad.

**Ver el historial.** En el detalle de una unidad: todos los eventos, quién los hizo y cuándo.

## Alertas de permanencia
El depósito tiene un plazo legal. La lista de inventario marca las unidades en niveles de aviso (60, 75 y 85 días) y las vencidas.

## Seguridad
- Tu sesión tiene vigencia limitada; si caduca, vuelve a ingresar.
- Tras varios intentos fallidos la cuenta se bloquea temporalmente.
- No compartas tu contraseña. Cada acción queda en la auditoría con tu nombre.

> Prototipo educativo, no certificado por Aduanas. La autorización de retiro es una verificación declarativa con doble control.
