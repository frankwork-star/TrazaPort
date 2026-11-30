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
    path: 'recepciones/:id/comprobante',
    canActivate: [roleGuard(...PERSONAL)],
    loadComponent: () => import('./features/comprobantes/comprobante-versiones').then((m) => m.ComprobanteVersiones),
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
    path: 'despachos',
    canActivate: [roleGuard(...PERSONAL, 'CLIENTE')],
    loadComponent: () => import('./features/despachos/despachos').then((m) => m.Despachos),
  },
  {
    path: 'despachos/nuevo',
    canActivate: [roleGuard('JEFE_OPERACIONES', 'ENCARGADO_DOCUMENTAL', 'OPERADOR', 'CLIENTE')],
    loadComponent: () => import('./features/despachos/despacho-nuevo').then((m) => m.DespachoNuevo),
  },
  {
    path: 'despachos/:id',
    canActivate: [roleGuard(...PERSONAL, 'CLIENTE')],
    loadComponent: () => import('./features/despachos/despacho-detalle').then((m) => m.DespachoDetalleComponent),
  },
  {
    path: 'inspecciones',
    canActivate: [roleGuard(...PERSONAL)],
    loadComponent: () => import('./features/inspecciones/inspecciones').then((m) => m.Inspecciones),
  },
  {
    path: 'incidencias',
    canActivate: [roleGuard(...PERSONAL)],
    loadComponent: () => import('./features/incidencias/incidencias').then((m) => m.IncidenciasPagina),
  },
  {
    path: 'desconsolidacion',
    canActivate: [roleGuard('OPERADOR')],
    loadComponent: () => import('./features/desconsolidacion/desconsolidacion').then((m) => m.Desconsolidacion),
  },
  {
    path: 'conciliacion',
    canActivate: [roleGuard('ENCARGADO_INVENTARIO', 'JEFE_OPERACIONES', 'ADMIN')],
    loadComponent: () => import('./features/conciliacion/conciliacion').then((m) => m.ConciliacionPagina),
  },
  {
    path: 'reportes',
    canActivate: [roleGuard('ADMIN', 'JEFE_OPERACIONES', 'ENCARGADO_INVENTARIO', 'ENCARGADO_DOCUMENTAL')],
    loadComponent: () => import('./features/reportes/reportes').then((m) => m.Reportes),
  },
  {
    path: 'ingresos',
    canActivate: [roleGuard(...PERSONAL, 'PORTERIA')],
    loadComponent: () => import('./features/ingresos/ingresos').then((m) => m.Ingresos),
  },
  {
    path: 'importar-manifiesto',
    canActivate: [roleGuard('ENCARGADO_DOCUMENTAL')],
    loadComponent: () => import('./features/importacion/importacion').then((m) => m.Importacion),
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
