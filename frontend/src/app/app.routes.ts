import { Routes } from '@angular/router';
import { roleGuard } from './core/role.guard';

export const routes: Routes = [
  { path: 'login', loadComponent: () => import('./features/login/login').then((m) => m.Login) },
  {
    path: '',
    pathMatch: 'full',
    canActivate: [roleGuard()],
    loadComponent: () => import('./features/inicio/inicio').then((m) => m.Inicio),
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
