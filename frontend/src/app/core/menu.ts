import { Rol } from './models';

export type NombreGrupo = 'Operación' | 'Documentación' | 'Control' | 'Administración';

export interface ItemMenu {
  etiqueta: string;
  ruta: string;
  /** Una línea, en lenguaje de bodega: qué se hace aquí. Se muestra en la pantalla de inicio. */
  descripcion: string;
  grupo: NombreGrupo;
  roles: Rol[]; // vacío = cualquier usuario autenticado
}

export interface GrupoMenu {
  nombre: NombreGrupo;
  items: ItemMenu[];
}

export const PERSONAL: Rol[] = ['ADMIN', 'JEFE_OPERACIONES', 'ENCARGADO_INVENTARIO', 'ENCARGADO_DOCUMENTAL', 'OPERADOR'];

/**
 * Menú de la aplicación. Solo decide qué se muestra; la seguridad real está en el backend (@PreAuthorize).
 * El orden de cada grupo es el orden de uso en la bodega.
 */
export const MENU: ItemMenu[] = [
  { grupo: 'Operación', etiqueta: 'Ingresos esperados', ruta: '/ingresos', roles: [...PERSONAL, 'PORTERIA'],
    descripcion: 'Qué carga llega hoy. Busca por BL, contenedor o patente.' },
  { grupo: 'Operación', etiqueta: 'Recepciones', ruta: '/recepciones', roles: PERSONAL,
    descripcion: 'Registra la llegada de un camión y emite el comprobante.' },
  { grupo: 'Operación', etiqueta: 'Movimientos', ruta: '/movimientos', roles: ['OPERADOR'],
    descripcion: 'Ubica o reubica una unidad con su código.' },
  { grupo: 'Operación', etiqueta: 'Inventario', ruta: '/inventario', roles: PERSONAL,
    descripcion: 'Busca unidades y revisa su estado y ubicación.' },
  { grupo: 'Operación', etiqueta: 'Despachos', ruta: '/despachos', roles: [...PERSONAL, 'CLIENTE'],
    descripcion: 'Solicita, valida y ejecuta retiros de carga.' },
  { grupo: 'Operación', etiqueta: 'Desconsolidación', ruta: '/desconsolidacion', roles: ['OPERADOR'],
    descripcion: 'Abre un contenedor y registra lo que trae.' },

  { grupo: 'Documentación', etiqueta: 'Documentos', ruta: '/documentos', roles: [...PERSONAL, 'PORTERIA'],
    descripcion: 'BL principales y hijos, y autorizaciones de retiro.' },
  { grupo: 'Documentación', etiqueta: 'Contenedores', ruta: '/contenedores', roles: [...PERSONAL, 'PORTERIA'],
    descripcion: 'Contenedores esperados, recibidos y despachados.' },
  { grupo: 'Documentación', etiqueta: 'Importar manifiesto', ruta: '/importar-manifiesto', roles: ['ENCARGADO_DOCUMENTAL'],
    descripcion: 'Carga documentos desde un archivo CSV.' },

  { grupo: 'Control', etiqueta: 'Inspecciones', ruta: '/inspecciones', roles: PERSONAL,
    descripcion: 'Registra inspecciones y retenciones de unidades.' },
  { grupo: 'Control', etiqueta: 'Incidencias', ruta: '/incidencias', roles: PERSONAL,
    descripcion: 'Faltantes, sobrantes y daños que siguen abiertos.' },
  { grupo: 'Control', etiqueta: 'Conciliación', ruta: '/conciliacion', roles: ['ADMIN', 'JEFE_OPERACIONES', 'ENCARGADO_INVENTARIO'],
    descripcion: 'Cuenta el inventario y ajusta las diferencias.' },
  { grupo: 'Control', etiqueta: 'Informes', ruta: '/reportes', roles: ['ADMIN', 'JEFE_OPERACIONES', 'ENCARGADO_INVENTARIO', 'ENCARGADO_DOCUMENTAL'],
    descripcion: 'Faltantes, subastables y recepciones, con descarga en CSV.' },

  { grupo: 'Administración', etiqueta: 'Clientes', ruta: '/clientes', roles: PERSONAL,
    descripcion: 'Importadores, exportadores y agentes.' },
  { grupo: 'Administración', etiqueta: 'Ubicaciones', ruta: '/ubicaciones', roles: PERSONAL,
    descripcion: 'Zonas, posiciones y capacidad de la bodega.' },
  { grupo: 'Administración', etiqueta: 'Parámetros', ruta: '/parametros', roles: ['ADMIN', 'JEFE_OPERACIONES'],
    descripcion: 'Plazos y límites del sistema.' },
  { grupo: 'Administración', etiqueta: 'Usuarios', ruta: '/usuarios', roles: ['ADMIN'],
    descripcion: 'Crea usuarios y asigna roles.' },
  { grupo: 'Administración', etiqueta: 'Auditoría', ruta: '/auditoria', roles: ['ADMIN'],
    descripcion: 'Quién hizo qué, y cuándo.' },
];

const ORDEN_GRUPOS: NombreGrupo[] = ['Operación', 'Documentación', 'Control', 'Administración'];

/** Grupos con solo los accesos que el rol puede usar. Los grupos vacíos no aparecen. */
export function menuVisible(tieneRol: (...roles: Rol[]) => boolean): GrupoMenu[] {
  return ORDEN_GRUPOS.map((nombre) => ({
    nombre,
    items: MENU.filter((i) => i.grupo === nombre && tieneRol(...i.roles)),
  })).filter((g) => g.items.length > 0);
}

export const ETIQUETA_ROL: Record<Rol, string> = {
  ADMIN: 'Administrador',
  JEFE_OPERACIONES: 'Jefe de operaciones',
  ENCARGADO_INVENTARIO: 'Encargado de inventario',
  ENCARGADO_DOCUMENTAL: 'Encargado documental',
  OPERADOR: 'Operador',
  PORTERIA: 'Portería',
  CLIENTE: 'Cliente',
};
