import { Component, OnInit, afterNextRender, inject, signal, viewChild } from '@angular/core';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { MatButtonModule } from '@angular/material/button';
import { UbicacionesService } from '../../core/catalogos.service';
import { mensajeError, codigoError } from '../../core/errores';
import { etiquetaEstado } from '../../core/etiquetas';
import { InventarioService, Unidad } from '../../core/inventario.service';
import { InputCodigo } from '../../shared/input-codigo';

/**
 * Ubicar o reubicar con lector: escanear la unidad (Enter) y escanear la ubicación (Enter).
 * El segundo Enter confirma el movimiento: 3 pulsaciones con el lector, sin tocar el mouse.
 */
@Component({
  selector: 'app-movimiento',
  imports: [RouterLink, MatButtonModule, InputCodigo],
  template: `
    <section class="pagina">
      <header class="cabecera">
        <h1>Movimiento de unidades</h1>
        <a mat-button routerLink="/inventario">Inventario</a>
      </header>

      <p class="paso">1. Escanea o digita el código de la unidad</p>
      <app-input-codigo #unidadInput etiqueta="Unidad" [deshabilitado]="cargando()" (enviado)="buscarUnidad($event)" />

      @if (unidad(); as u) {
        <div class="ficha" aria-live="polite">
          <strong class="codigo">{{ u.codigo }}</strong> — {{ u.descripcion }}<br />
          Ahora en: <strong>{{ u.ubicacionCodigo ?? 'sin ubicar' }}</strong> · {{ etiqueta(u.estadoOperativo) }} · {{ etiqueta(u.estadoAduanero) }}
        </div>
        <p class="paso">2. Escanea o digita la ubicación destino</p>
        <app-input-codigo #destinoInput etiqueta="Ubicación destino" placeholder="Ej.: A-01-01-1" [deshabilitado]="cargando()" (enviado)="mover($event)" />
        <button mat-button type="button" (click)="reiniciar()">Cancelar</button>
      }

      @if (error()) { <p class="error" role="alert">{{ error() }}</p> }
      @if (exito()) { <p class="exito" role="status">{{ exito() }}</p> }
    </section>
  `,
  styles: `
    .pagina { padding: 24px; max-width: 720px; }
    .cabecera { display: flex; justify-content: space-between; align-items: center; }
    .paso { font-weight: 600; margin: 16px 0 4px; }
    .ficha { border: 1px solid #8884; border-radius: 8px; padding: 10px 12px; margin: 8px 0; }
    .codigo { font-family: ui-monospace, monospace; letter-spacing: .06em; }
    .error { color: #b3261e; } .exito { color: #1b6e2f; font-weight: 600; }
    @media (max-width: 720px) { .pagina { padding: 12px; } }
  `,
})
export class Movimiento implements OnInit {
  private readonly api = inject(InventarioService);
  private readonly ubicaciones = inject(UbicacionesService);
  private readonly route = inject(ActivatedRoute);
  protected readonly etiqueta = etiquetaEstado;

  private readonly unidadInput = viewChild<InputCodigo>('unidadInput');
  private readonly destinoInput = viewChild<InputCodigo>('destinoInput');

  protected readonly unidad = signal<Unidad | null>(null);
  protected readonly cargando = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly exito = signal<string | null>(null);

  constructor() {
    afterNextRender(() => {
      if (!this.unidad()) this.unidadInput()?.enfocar();
    });
  }

  ngOnInit(): void {
    const codigo = this.route.snapshot.queryParamMap.get('codigo');
    if (codigo) {
      this.buscarUnidad(codigo);
    }
  }

  protected buscarUnidad(codigo: string, limpiarMensajes = true): void {
    if (limpiarMensajes) {
      this.error.set(null);
      this.exito.set(null);
    }
    this.cargando.set(true);
    this.api.porCodigo(codigo).subscribe({
      next: (u) => {
        this.unidad.set(u);
        this.cargando.set(false);
        setTimeout(() => this.destinoInput()?.enfocar());
      },
      error: (e) => {
        this.cargando.set(false);
        this.unidad.set(null);
        this.error.set(mensajeError(e));
        this.unidadInput()?.enfocar();
      },
    });
  }

  protected mover(codigoUbicacion: string): void {
    const u = this.unidad();
    if (!u) return;
    this.error.set(null);
    this.cargando.set(true);
    this.ubicaciones.listar(codigoUbicacion, '', false, 0, 10).subscribe({
      next: (p) => {
        const destino = p.content.find((x) => x.codigo.toUpperCase() === codigoUbicacion.toUpperCase());
        if (!destino) {
          this.fallo(`No existe la ubicación ${codigoUbicacion}.`);
          return;
        }
        this.api
          .mover({ unidadId: u.id, ubicacionDestinoId: destino.id, version: u.version, equipo: null, observaciones: null })
          .subscribe({
            next: (nueva) => {
              this.exito.set(`${nueva.codigo} ubicada en ${nueva.ubicacionCodigo}.`);
              this.reiniciar(false);
            },
            error: (e) => {
              this.fallo(mensajeError(e));
              if (codigoError(e) === 'RN_VERSION_CONFLICTO') {
                this.buscarUnidad(u.codigo, false); // recarga la versión vigente y conserva el aviso
              }
            },
          });
      },
      error: (e) => this.fallo(mensajeError(e)),
    });
  }

  protected reiniciar(limpiarMensajes = true): void {
    this.unidad.set(null);
    this.cargando.set(false);
    if (limpiarMensajes) {
      this.error.set(null);
      this.exito.set(null);
    }
    setTimeout(() => this.unidadInput()?.enfocar());
  }

  private fallo(mensaje: string): void {
    this.cargando.set(false);
    this.error.set(mensaje);
    setTimeout(() => this.destinoInput()?.enfocar());
  }
}
