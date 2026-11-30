# DER de TrazaPort (generado desde las migraciones Flyway V1 a V5)

> Se renderiza solo en GitHub (Mermaid). Para el documento: abre este archivo en GitHub, captura el diagrama, o pégalo en https://mermaid.live y exporta PNG/SVG.

```mermaid
erDiagram
  roles {
    smallint id PK
    varchar codigo
  }
  clientes {
    uuid id PK
    varchar rut
    varchar razon_social
    varchar tipo
    varchar email_contacto
    boolean activo
    timestamptz creado_en
  }
  usuarios {
    uuid id PK
    smallint rol_id FK
    uuid cliente_id FK
    varchar email
    varchar password_hash
    varchar nombre_completo
    boolean activo
    smallint intentos_fallidos
    timestamptz bloqueado_hasta
    timestamptz ultimo_login
    timestamptz creado_en
  }
  refresh_tokens {
    uuid id PK
    uuid usuario_id FK
    char token_hash
    timestamptz expira_en
    boolean revocado
    uuid reemplazado_por FK
    timestamptz creado_en
  }
  parametros {
    varchar clave PK
    varchar valor
    varchar descripcion
  }
  numeradores {
    varchar nombre PK
    bigint ultimo
  }
  auditoria {
    bigserial id PK
    uuid usuario_id
    varchar accion
    varchar entidad
    varchar entidad_id
    jsonb valor_anterior
    jsonb valor_nuevo
    inet ip_origen
    timestamptz fecha_hora
  }
  ubicaciones {
    uuid id PK
    varchar codigo
    varchar tipo_zona
    varchar zona
    smallint fila
    smallint posicion
    smallint nivel
    smallint capacidad
    boolean activa
    timestamptz creada_en
  }
  documentos_transporte {
    uuid id PK
    varchar numero
    varchar tipo
    uuid documento_padre_id FK
    uuid cliente_id FK
    uuid agente_id FK
    varchar manifiesto
    varchar naviera
    varchar nave_viaje
    varchar tipo_operacion
    int bultos_declarados
    numeric peso_declarado_kg
    numeric volumen_declarado_m3
    numeric valor_cif_usd
    varchar estado_aduanero
    varchar autorizacion_ref
    date autorizacion_fecha
    uuid autorizacion_registrada_por FK
    uuid autorizacion_confirmada_por FK
    date fecha_arribo_estimada
    timestamptz creado_en
    is autorizacion_confirmada_por
  }
  contenedores {
    uuid id PK
    char numero
    varchar tipo_tamano
    uuid documento_id FK
    varchar sello
    varchar estado
    timestamptz creado_en
  }
  recepciones {
    uuid id PK
    uuid documento_id FK
    uuid contenedor_id FK
    uuid usuario_id FK
    varchar patente_camion
    varchar nombre_conductor
    varchar rut_conductor
    varchar sello_recibido
    numeric peso_recibido_kg
    varchar tipo_peso
    int bultos_recibidos
    text observaciones_embalaje
    varchar estado
    varchar origen
    timestamptz fecha_hora_evento
    timestamptz fecha_hora_registro
    varchar idempotency_key
  }
  comprobantes_recepcion {
    uuid id PK
    uuid recepcion_id FK
    bigint numero
    int version
    uuid reemplaza_a FK
    varchar tipo_peso
    numeric peso_kg
    int bultos
    varchar ref_autorizacion_aduana
    varchar motivo
    boolean anulado
    timestamptz fecha_emision
  }
  unidades_logisticas {
    uuid id PK
    char codigo_corto
    varchar codigo_externo
    char sscc
    varchar tipo
    uuid padre_id FK
    uuid contenedor_id FK
    uuid documento_id FK
    uuid cliente_id FK
    uuid recepcion_id FK
    uuid comprobante_id FK
    uuid ubicacion_id FK
    varchar descripcion
    int bultos
    numeric peso_kg
    numeric volumen_m3
    numeric valor_cif_usd
    varchar estado_fisico
    varchar estado_aduanero
    varchar estado_operativo
    boolean identificacion_debil
    date fecha_recepcion
    date fecha_limite_deposito
    date prorroga_hasta
    varchar prorroga_ref
    int version
  }
  eventos_trazabilidad {
    bigserial id PK
    uuid unidad_id FK
    varchar tipo_evento
    uuid ubicacion_origen_id FK
    uuid ubicacion_destino_id FK
    uuid usuario_id FK
    varchar equipo
    varchar documento_ref
    text observaciones
    varchar origen
    timestamptz fecha_hora_evento
    timestamptz fecha_hora_registro
    char hash_anterior
    char hash_evento
  }
  incidencias {
    uuid id PK
    uuid unidad_id FK
    uuid recepcion_id FK
    uuid documento_id FK
    varchar tipo
    int bultos_diferencia
    numeric kilos_diferencia
    text descripcion
    varchar estado
    uuid detectada_por FK
    text resolucion
    timestamptz creado_en
    timestamptz cerrada_en
  }
  despachos {
    uuid id PK
    bigint numero
    uuid cliente_id FK
    varchar estado
    varchar documento_ref
    text motivos_bloqueo
    uuid solicitado_por FK
    uuid validado_por FK
    uuid ejecutado_por FK
    varchar patente_camion
    varchar nombre_conductor
    varchar rut_conductor
    varchar idempotency_key
    timestamptz creado_en
    timestamptz validado_en
    timestamptz ejecutado_en
  }
  despacho_detalle {
    uuid despacho_id FK
    uuid unidad_id FK
    int bultos_retirados
  }
  roles ||--o{ usuarios : "rol_id"
  clientes ||--o{ usuarios : "cliente_id"
  usuarios ||--o{ refresh_tokens : "usuario_id"
  refresh_tokens ||--o{ refresh_tokens : "reemplazado_por"
  documentos_transporte ||--o{ documentos_transporte : "documento_padre_id"
  clientes ||--o{ documentos_transporte : "cliente_id"
  clientes ||--o{ documentos_transporte : "agente_id"
  usuarios ||--o{ documentos_transporte : "autorizacion_registrada_por"
  usuarios ||--o{ documentos_transporte : "autorizacion_confirmada_por"
  documentos_transporte ||--o{ contenedores : "documento_id"
  documentos_transporte ||--o{ recepciones : "documento_id"
  contenedores ||--o{ recepciones : "contenedor_id"
  usuarios ||--o{ recepciones : "usuario_id"
  recepciones ||--o{ comprobantes_recepcion : "recepcion_id"
  comprobantes_recepcion ||--o{ comprobantes_recepcion : "reemplaza_a"
  unidades_logisticas ||--o{ unidades_logisticas : "padre_id"
  contenedores ||--o{ unidades_logisticas : "contenedor_id"
  documentos_transporte ||--o{ unidades_logisticas : "documento_id"
  clientes ||--o{ unidades_logisticas : "cliente_id"
  recepciones ||--o{ unidades_logisticas : "recepcion_id"
  comprobantes_recepcion ||--o{ unidades_logisticas : "comprobante_id"
  ubicaciones ||--o{ unidades_logisticas : "ubicacion_id"
  unidades_logisticas ||--o{ eventos_trazabilidad : "unidad_id"
  ubicaciones ||--o{ eventos_trazabilidad : "ubicacion_origen_id"
  ubicaciones ||--o{ eventos_trazabilidad : "ubicacion_destino_id"
  usuarios ||--o{ eventos_trazabilidad : "usuario_id"
  unidades_logisticas ||--o{ incidencias : "unidad_id"
  recepciones ||--o{ incidencias : "recepcion_id"
  documentos_transporte ||--o{ incidencias : "documento_id"
  usuarios ||--o{ incidencias : "detectada_por"
  clientes ||--o{ despachos : "cliente_id"
  usuarios ||--o{ despachos : "solicitado_por"
  usuarios ||--o{ despachos : "validado_por"
  usuarios ||--o{ despachos : "ejecutado_por"
  despachos ||--o{ despacho_detalle : "despacho_id"
  unidades_logisticas ||--o{ despacho_detalle : "unidad_id"
```
