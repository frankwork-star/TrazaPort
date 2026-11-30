import { Component, computed, inject } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatToolbarModule } from '@angular/material/toolbar';
import { Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { AuthStore } from './core/auth.store';
import { Rol } from './core/models';

interface ItemMenu {
  etiqueta: string;
  ruta: string;
  roles: Rol[]; // vacío = cualquier usuario autenticado
}

const PERSONAL: Rol[] = ['ADMIN', 'JEFE_OPERACIONES', 'ENCARGADO_INVENTARIO', 'ENCARGADO_DOCUMENTAL', 'OPERADOR'];

/** El menú muestra solo lo permitido; la seguridad real está en el backend (@PreAuthorize). */
const MENU: ItemMenu[] = [
  { etiqueta: 'Inicio', ruta: '/', roles: [] },
  { etiqueta: 'Documentos', ruta: '/documentos', roles: [...PERSONAL, 'PORTERIA'] },
  { etiqueta: 'Recepciones', ruta: '/recepciones', roles: PERSONAL },
  { etiqueta: 'Inventario', ruta: '/inventario', roles: PERSONAL },
  { etiqueta: 'Movimientos', ruta: '/movimientos', roles: ['OPERADOR'] },
  { etiqueta: 'Inspecciones', ruta: '/inspecciones', roles: PERSONAL },
  { etiqueta: 'Incidencias', ruta: '/incidencias', roles: PERSONAL },
  { etiqueta: 'Despachos', ruta: '/despachos', roles: [...PERSONAL, 'CLIENTE'] },
  { etiqueta: 'Contenedores', ruta: '/contenedores', roles: [...PERSONAL, 'PORTERIA'] },
  { etiqueta: 'Desconsolidación', ruta: '/desconsolidacion', roles: ['OPERADOR'] },
  { etiqueta: 'Conciliación', ruta: '/conciliacion', roles: ['ADMIN', 'JEFE_OPERACIONES', 'ENCARGADO_INVENTARIO'] },
  { etiqueta: 'Informes', ruta: '/reportes', roles: ['ADMIN', 'JEFE_OPERACIONES', 'ENCARGADO_INVENTARIO', 'ENCARGADO_DOCUMENTAL'] },
  { etiqueta: 'Ingresos esperados', ruta: '/ingresos', roles: [...PERSONAL, 'PORTERIA'] },
  { etiqueta: 'Importar manifiesto', ruta: '/importar-manifiesto', roles: ['ENCARGADO_DOCUMENTAL'] },
  { etiqueta: 'Clientes', ruta: '/clientes', roles: PERSONAL },
  { etiqueta: 'Ubicaciones', ruta: '/ubicaciones', roles: PERSONAL },
  { etiqueta: 'Parámetros', ruta: '/parametros', roles: ['ADMIN', 'JEFE_OPERACIONES'] },
  { etiqueta: 'Usuarios', ruta: '/usuarios', roles: ['ADMIN'] },
  { etiqueta: 'Auditoría', ruta: '/auditoria', roles: ['ADMIN'] },
];

@Component({
  selector: 'app-root',
  imports: [RouterOutlet, RouterLink, RouterLinkActive, MatToolbarModule, MatButtonModule],
  templateUrl: './app.html',
  styleUrl: './app.scss',
})
export class App {
  protected readonly auth = inject(AuthStore);
  private readonly router = inject(Router);

  protected readonly menu = computed(() => MENU.filter((i) => this.auth.tieneRol(...i.roles)));

  protected salir(): void {
    this.auth.logout().subscribe(() => void this.router.navigate(['/login']));
  }
}
