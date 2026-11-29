export type Rol =
  | 'ADMIN'
  | 'JEFE_OPERACIONES'
  | 'ENCARGADO_INVENTARIO'
  | 'ENCARGADO_DOCUMENTAL'
  | 'OPERADOR'
  | 'PORTERIA'
  | 'CLIENTE';

export const ROLES: Rol[] = [
  'ADMIN',
  'JEFE_OPERACIONES',
  'ENCARGADO_INVENTARIO',
  'ENCARGADO_DOCUMENTAL',
  'OPERADOR',
  'PORTERIA',
  'CLIENTE',
];

export interface Usuario {
  id: string;
  email: string;
  nombreCompleto: string;
  rol: Rol;
  clienteId: string | null;
  activo: boolean;
  ultimoLogin: string | null;
}

export interface LoginRespuesta {
  accessToken: string;
  expiresIn: number;
  usuario: Usuario;
}

export interface Pagina<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
}

export interface AuditoriaRegistro {
  id: number;
  usuarioId: string | null;
  usuarioEmail: string | null;
  accion: string;
  entidad: string;
  entidadId: string | null;
  valorAnterior: string | null;
  valorNuevo: string | null;
  ipOrigen: string | null;
  fechaHora: string;
}

// ---------- Épica 2: catálogos ----------
export type TipoCliente = 'IMPORTADOR' | 'EXPORTADOR' | 'AGENTE_ADUANA' | 'AGENTE_CARGA';
export const TIPOS_CLIENTE: TipoCliente[] = ['IMPORTADOR', 'EXPORTADOR', 'AGENTE_ADUANA', 'AGENTE_CARGA'];

export interface Cliente {
  id: string;
  rut: string;
  razonSocial: string;
  tipo: TipoCliente;
  emailContacto: string | null;
  activo: boolean;
  creadoEn: string;
}

export type TipoZona = 'NORMAL' | 'INSPECCION' | 'RETENIDA' | 'SUBASTA' | 'DESPACHO';
export const TIPOS_ZONA: TipoZona[] = ['NORMAL', 'INSPECCION', 'RETENIDA', 'SUBASTA', 'DESPACHO'];

export interface Ubicacion {
  id: string;
  codigo: string;
  tipoZona: TipoZona;
  zona: string;
  fila: number;
  posicion: number;
  nivel: number;
  capacidad: number;
  ocupacion: number;
  activa: boolean;
}

export interface Parametro {
  clave: string;
  valor: string;
  descripcion: string | null;
}
