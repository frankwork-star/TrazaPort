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

/** El menú muestra solo lo permitido; la seguridad real está en el backend (@PreAuthorize). */
const MENU: ItemMenu[] = [
  { etiqueta: 'Inicio', ruta: '/', roles: [] },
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
