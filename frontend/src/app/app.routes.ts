import { Routes } from '@angular/router';
import { roleGuard } from './core/role.guard';
import { Rol } from './core/models';

const PERSONAL: Rol[] = ['ADMIN', 'JEFE_OPERACIONES', 'ENCARGADO_INVENTARIO', 'ENCARGADO_DOCUMENTAL', 'OPERADOR'];

export const routes: Routes = [
  { path: 'login', loadComponent: () => import('./features/login/login').then((m) => m.Login) },
  {
    path: '',
    pathMatch: 'full',
    canActivate: [roleGuard()],
    loadComponent: () => import('./features/inicio/inicio').then((m) => m.Inicio),
  },
  {
    path: 'documentos',
    canActivate: [roleGuard(...PERSONAL, 'PORTERIA')],
    loadComponent: () => import('./features/documentos/documentos').then((m) => m.Documentos),
  },
  {
    path: 'documentos/:id',
    canActivate: [roleGuard(...PERSONAL, 'PORTERIA')],
    loadComponent: () =>
      import('./features/documentos/documento-detalle').then((m) => m.DocumentoDetalleComponent),
  },
  {
    path: 'recepciones',
    canActivate: [roleGuard(...PERSONAL)],
    loadComponent: () => import('./features/recepciones/recepciones').then((m) => m.Recepciones),
  },
  {
    path: 'recepciones/nueva',
    canActivate: [roleGuard('OPERADOR')],
    loadComponent: () => import('./features/recepciones/recepcion-nueva').then((m) => m.RecepcionNueva),
  },
  {
    path: 'recepciones/:id',
    canActivate: [roleGuard(...PERSONAL)],
    loadComponent: () => import('./features/recepciones/recepcion-detalle').then((m) => m.RecepcionDetalleComponent),
  },
  {
    path: 'inventario',
    canActivate: [roleGuard(...PERSONAL)],
    loadComponent: () => import('./features/inventario/inventario').then((m) => m.Inventario),
  },
  {
    path: 'inventario/:id',
    canActivate: [roleGuard(...PERSONAL)],
    loadComponent: () => import('./features/inventario/unidad-detalle').then((m) => m.UnidadDetalleComponent),
  },
  {
    path: 'movimientos',
    canActivate: [roleGuard('OPERADOR')],
    loadComponent: () => import('./features/inventario/movimiento').then((m) => m.Movimiento),
  },
  {
    path: 'contenedores',
    canActivate: [roleGuard(...PERSONAL, 'PORTERIA')],
    loadComponent: () => import('./features/contenedores/contenedores').then((m) => m.Contenedores),
  },
  {
    path: 'clientes',
    canActivate: [roleGuard(...PERSONAL)],
    loadComponent: () => import('./features/clientes/clientes').then((m) => m.Clientes),
  },
  {
    path: 'ubicaciones',
    canActivate: [roleGuard(...PERSONAL)],
    loadComponent: () => import('./features/ubicaciones/ubicaciones').then((m) => m.Ubicaciones),
  },
  {
    path: 'parametros',
    canActivate: [roleGuard('ADMIN', 'JEFE_OPERACIONES')],
    loadComponent: () => import('./features/parametros/parametros').then((m) => m.Parametros),
  },
  {
    path: 'usuarios',
    canActivate: [roleGuard('ADMIN')],
    loadComponent: () => import('./features/usuarios/usuarios').then((m) => m.Usuarios),
  },
  {
    path: 'auditoria',
    canActivate: [roleGuard('ADMIN')],
    loadComponent: () => import('./features/auditoria/auditoria').then((m) => m.Auditoria),
  },
  { path: '**', redirectTo: '' },
];
