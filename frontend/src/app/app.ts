import { A11yModule } from '@angular/cdk/a11y';
import { BreakpointObserver } from '@angular/cdk/layout';
import { Component, ElementRef, computed, effect, inject, signal, viewChild } from '@angular/core';
import { takeUntilDestroyed, toSignal } from '@angular/core/rxjs-interop';
import { NavigationEnd, Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { filter, map } from 'rxjs';
import { AuthStore } from './core/auth.store';
import { ETIQUETA_ROL, menuVisible } from './core/menu';

@Component({
  selector: 'app-root',
  imports: [RouterOutlet, RouterLink, RouterLinkActive, A11yModule],
  templateUrl: './app.html',
  styleUrl: './app.scss',
})
export class App {
  protected readonly auth = inject(AuthStore);
  private readonly router = inject(Router);

  /** Por debajo de 960 px el menú pasa a ser un cajón que se abre con el botón de la barra. */
  protected readonly movil = toSignal(
    inject(BreakpointObserver)
      .observe('(max-width: 959.98px)')
      .pipe(map((r) => r.matches)),
    { initialValue: false },
  );
  protected readonly abierto = signal(false);

  protected readonly grupos = computed(() => menuVisible((...roles) => this.auth.tieneRol(...roles)));
  protected readonly rolEtiqueta = computed(() => {
    const rol = this.auth.rol();
    return rol ? ETIQUETA_ROL[rol] : '';
  });

  private readonly botonMenu = viewChild<ElementRef<HTMLButtonElement>>('botonMenu');
  private readonly principal = viewChild<ElementRef<HTMLElement>>('principal');

  constructor() {
    // Al navegar con el cajón abierto, se cierra y el foco pasa al contenido nuevo.
    this.router.events
      .pipe(
        filter((e) => e instanceof NavigationEnd),
        takeUntilDestroyed(),
      )
      .subscribe(() => {
        if (this.abierto()) {
          this.abierto.set(false);
          // Se espera a que Angular quite `inert` del contenido antes de mover el foco.
          setTimeout(() => this.principal()?.nativeElement.focus({ preventScroll: true }));
        }
      });

    // Si la ventana se ensancha, el cajón deja de estar "abierto".
    effect(() => {
      if (!this.movil()) this.abierto.set(false);
    });
  }

  protected alternar(): void {
    this.abierto.update((v) => !v);
  }

  protected cerrar(): void {
    if (!this.abierto()) return;
    this.abierto.set(false);
    setTimeout(() => this.botonMenu()?.nativeElement.focus());
  }

  protected irAlContenido(evento: Event): void {
    evento.preventDefault();
    this.principal()?.nativeElement.focus();
  }

  protected salir(): void {
    this.auth.logout().subscribe(() => void this.router.navigate(['/login']));
  }
}
