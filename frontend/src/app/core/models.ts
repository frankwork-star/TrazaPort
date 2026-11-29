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
