import { Component, computed, inject } from '@angular/core';
import { RouterLink } from '@angular/router';
import { AuthStore } from '../../core/auth.store';
import { ETIQUETA_ROL, menuVisible } from '../../core/menu';

@Component({
  selector: 'app-inicio',
  imports: [RouterLink],
  template: `
    <section class="pagina">
      <header class="cabecera">
        <h1>Hola, {{ auth.usuario()?.nombreCompleto }}</h1>
        <p class="rol">{{ rolEtiqueta() }}</p>
      </header>

      @for (g of grupos(); track g.nombre) {
        <section class="bloque" [attr.aria-labelledby]="'inicio-' + $index">
          <h2 [id]="'inicio-' + $index">{{ g.nombre }}</h2>
          <ul class="accesos">
            @for (item of g.items; track item.ruta) {
              <li>
                <a class="acceso" [routerLink]="item.ruta">
                  <span class="nombre">{{ item.etiqueta }}</span>
                  <span class="resumen">{{ item.descripcion }}</span>
                </a>
              </li>
            }
          </ul>
        </section>
      }
    </section>
  `,
  styles: `
    .rol { margin: 0; color: #595959; }
    .bloque h2 { margin-top: 32px; }
    .accesos {
      display: grid;
      grid-template-columns: repeat(auto-fill, minmax(min(100%, 15rem), 1fr));
      gap: 12px;
      margin: 0;
      padding: 0;
      list-style: none;
    }
    .accesos li { max-width: none; }
    .acceso {
      display: flex;
      flex-direction: column;
      gap: 4px;
      height: 100%;
      box-sizing: border-box;
      min-height: 5.5rem;
      padding: 16px;
      border: 1.5px solid #000;
      border-radius: 4px;
      color: #000;
      text-decoration: none;
      transition: background-color .15s ease, color .15s ease;
    }
    .nombre { font-size: 1.0625rem; font-weight: 700; }
    .resumen { color: #595959; font-size: .875rem; line-height: 1.4; }
    .acceso:hover, .acceso:focus-visible { background: #000; color: #fff; }
    .acceso:hover .resumen, .acceso:focus-visible .resumen { color: #d6d6d6; }
  `,
})
export class Inicio {
  protected readonly auth = inject(AuthStore);
  protected readonly grupos = computed(() => menuVisible((...roles) => this.auth.tieneRol(...roles)));
  protected readonly rolEtiqueta = computed(() => {
    const rol = this.auth.rol();
    return rol ? ETIQUETA_ROL[rol] : '';
  });
}
