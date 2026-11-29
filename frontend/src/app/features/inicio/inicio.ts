import { Component, inject } from '@angular/core';
import { AuthStore } from '../../core/auth.store';

@Component({
  selector: 'app-inicio',
  template: `
    <section class="pagina">
      <h1>Hola, {{ auth.usuario()?.nombreCompleto }}</h1>
      <p>Rol: <strong>{{ auth.rol() }}</strong></p>
      <p>Aquí irán los accesos de cada módulo a medida que avance el proyecto.</p>
    </section>
  `,
  styles: `.pagina { padding: 24px; }`,
})
export class Inicio {
  protected readonly auth = inject(AuthStore);
}
