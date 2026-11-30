import { Component, OnInit, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatPaginatorModule, PageEvent } from '@angular/material/paginator';
import { MatSelectModule } from '@angular/material/select';
import { RouterLink } from '@angular/router';
import { AuthStore } from '../../core/auth.store';
import {
  Conciliacion, ConciliacionesService, conteoValido, ESTADOS_CONCILIACION, motivoRequerido, puedeAprobar,
} from '../../core/conciliaciones.service';
import { mensajeError } from '../../core/errores';
import { etiquetaEstado } from '../../core/etiquetas';
import { InventarioService, Unidad } from '../../core/inventario.service';
import { InputCodigo } from '../../shared/input-codigo';

@Component({
  selector: 'app-conciliacion',
  imports: [
    RouterLink, DatePipe, FormsModule, MatPaginatorModule, MatButtonModule, MatFormFieldModule, MatInputModule,
    MatSelectModule, InputCodigo,
  ],
  template: `
    <section class="pagina">
      <header class="cabecera">
        <h1>Conciliación de inventario</h1>
        @if (puedeContar) {
          <button mat-flat-button type="button" (click)="formAbierto.set(!formAbierto())">
            {{ formAbierto() ? 'Cerrar formulario' : 'Nuevo conteo' }}
          </button>
        }
      </header>
      <p class="nota">
        El encargado de inventario cuenta los bultos físicos. Si difieren del sistema, el ajuste queda pendiente hasta
        que un jefe de operaciones <strong>distinto de quien contó</strong> lo apruebe.
      </p>

      @if (formAbierto()) {
        <div class="tarjeta">
          <h2>Nuevo conteo</h2>
          <app-input-codigo etiqueta="Código de la unidad" (enviado)="buscarUnidad($event)" />
          @if (unidad(); as u) {
            <p class="unidad"><strong>{{ u.codigo }}</strong> — {{ u.descripcion }}. El sistema registra
              <strong>{{ u.bultos }}</strong> bultos.</p>
            <form class="form" (submit)="$event.preventDefault(); contar(u)">
              <mat-form-field appearance="outline">
                <mat-label>Bultos contados</mat-label>
                <input matInput type="number" min="1" step="1" [(ngModel)]="fisicos" name="fisicos" />
              </mat-form-field>
              @if (pideMotivo(u)) {
                <mat-form-field appearance="outline" class="ancho">
                  <mat-label>Motivo de la diferencia (obligatorio)</mat-label>
                  <textarea matInput rows="3" maxlength="500" [(ngModel)]="motivo" name="motivo"></textarea>
                </mat-form-field>
              }
              <div class="acciones">
                <button mat-flat-button type="submit" [disabled]="enviando() || !valido(u)">Registrar conteo</button>
              </div>
            </form>
          }
          @if (errorForm()) { <p class="error" role="alert">{{ errorForm() }}</p> }
        </div>
      }
      @if (mensaje()) { <p class="ok" role="status">{{ mensaje() }}</p> }

      <form class="filtros" (submit)="$event.preventDefault()">
        <mat-form-field appearance="outline">
          <mat-label>Estado</mat-label>
          <mat-select [value]="estado()" (selectionChange)="estado.set($event.value); buscar()">
            <mat-option value="">Todos</mat-option>
            @for (e of estados; track e) { <mat-option [value]="e">{{ etiqueta(e) }}</mat-option> }
          </mat-select>
        </mat-form-field>
      </form>

      @if (error()) { <p class="error" role="alert">{{ error() }}</p> }

      @for (c of filas(); track c.id) {
        <article class="conciliacion">
          <header>
            <strong><a [routerLink]="['/inventario', c.unidadId]">{{ c.unidadCodigo }}</a></strong>
            <span class="estado">{{ etiqueta(c.estado) }}</span>
            <span class="meta">{{ c.fechaHora | date: 'dd-MM-yyyy HH:mm' }} · contó {{ c.contadoPor }}</span>
          </header>
          <p>
            Sistema: <strong>{{ c.bultosSistema }}</strong> · Físico: <strong>{{ c.bultosFisicos }}</strong> ·
            Diferencia: <strong>{{ c.diferencia > 0 ? '+' : '' }}{{ c.diferencia }}</strong>
          </p>
          @if (c.motivo) { <p class="meta">Motivo: {{ c.motivo }}</p> }
          @if (c.aprobadoPor) {
            <p class="meta">Aprobó {{ c.aprobadoPor }} el {{ c.aprobadaEn | date: 'dd-MM-yyyy HH:mm' }}</p>
          }
          @if (c.estado === 'PENDIENTE' || c.estado === 'INVESTIGANDO') {
            <div class="acciones">
              @if (c.estado === 'PENDIENTE' && puedeInvestigar) {
                <button mat-stroked-button type="button" (click)="investigar(c)">Investigar</button>
              }
              @if (puedeAjustar) {
                <button mat-flat-button type="button" [disabled]="!aprobable(c)" (click)="ajustar(c)">Aprobar ajuste</button>
                @if (!aprobable(c)) {
                  <span class="meta">Otro jefe debe aprobar: tú realizaste el conteo.</span>
                }
              }
            </div>
          }
        </article>
      }
      @if (filas().length === 0) { <p class="nota">No hay conciliaciones que mostrar.</p> }
      <mat-paginator [length]="total()" [pageSize]="tamano" [pageIndex]="pagina()" [pageSizeOptions]="[10, 20, 50]" (page)="cambiarPagina($event)" />
    </section>
  `,
  styles: `
    .pagina { padding: 24px; } .cabecera { display: flex; justify-content: space-between; align-items: center; }
    .tarjeta, .conciliacion { border: 1px solid #c8c8c8; border-radius: 8px; padding: 16px; margin-bottom: 16px; }
    .conciliacion header { display: flex; gap: 12px; align-items: baseline; flex-wrap: wrap; }
    .estado { border: 1px solid currentColor; border-radius: 12px; padding: 0 8px; font-size: .85em; }
    .meta { opacity: .75; font-size: .9em; } .form { display: flex; flex-wrap: wrap; gap: 12px; align-items: flex-start; }
    .ancho { flex: 1 1 100%; } .acciones { display: flex; gap: 8px; margin-top: 8px; flex-wrap: wrap; align-items: center; }
    .error { color: #b3261e; } .ok { color: #1b6e2d; } .nota { opacity: .75; }
    @media (max-width: 720px) { .pagina { padding: 12px; } }
  `,
})
export class ConciliacionPagina implements OnInit {
  private readonly api = inject(ConciliacionesService);
  private readonly inventario = inject(InventarioService);
  private readonly auth = inject(AuthStore);
  protected readonly puedeContar = this.auth.tieneRol('ENCARGADO_INVENTARIO');
  protected readonly puedeInvestigar = this.auth.tieneRol('ENCARGADO_INVENTARIO', 'JEFE_OPERACIONES');
  protected readonly puedeAjustar = this.auth.tieneRol('JEFE_OPERACIONES');
  protected readonly etiqueta = etiquetaEstado;
  protected readonly estados = ESTADOS_CONCILIACION;

  protected readonly filas = signal<Conciliacion[]>([]);
  protected readonly total = signal(0);
  protected readonly pagina = signal(0);
  protected tamano = 20;
  protected readonly estado = signal('');
  protected readonly error = signal<string | null>(null);
  protected readonly mensaje = signal<string | null>(null);

  protected readonly formAbierto = signal(false);
  protected readonly unidad = signal<Unidad | null>(null);
  protected readonly enviando = signal(false);
  protected readonly errorForm = signal<string | null>(null);
  protected fisicos: number | null = null;
  protected motivo = '';

  ngOnInit(): void {
    this.cargar();
  }

  protected pideMotivo(u: Unidad): boolean {
    return motivoRequerido(u.bultos, this.fisicos);
  }

  protected valido(u: Unidad): boolean {
    return conteoValido(u.bultos, this.fisicos, this.motivo);
  }

  protected aprobable(c: Conciliacion): boolean {
    return puedeAprobar(c, this.auth.usuario()?.email ?? null);
  }

  protected buscarUnidad(codigo: string): void {
    this.errorForm.set(null);
    this.inventario.porCodigo(codigo).subscribe({
      next: (u) => {
        this.unidad.set(u);
        this.fisicos = u.bultos;
        this.motivo = '';
      },
      error: (e) => {
        this.unidad.set(null);
        this.errorForm.set(mensajeError(e));
      },
    });
  }

  protected contar(u: Unidad): void {
    this.enviando.set(true);
    this.errorForm.set(null);
    this.api.contar(u.id, this.fisicos as number, this.pideMotivo(u) ? this.motivo.trim() : null).subscribe({
      next: (c) => {
        this.enviando.set(false);
        this.mensaje.set(
          c.estado === 'CONFORME'
            ? `Conteo conforme para ${u.codigo}.`
            : `Conteo registrado para ${u.codigo}: queda pendiente de aprobación de un jefe.`,
        );
        this.unidad.set(null);
        this.formAbierto.set(false);
        this.buscar();
      },
      error: (e) => {
        this.enviando.set(false);
        this.errorForm.set(mensajeError(e));
      },
    });
  }

  protected investigar(c: Conciliacion): void {
    this.api.investigar(c.id).subscribe({ next: () => this.cargar(), error: (e) => this.error.set(mensajeError(e)) });
  }

  protected ajustar(c: Conciliacion): void {
    this.error.set(null);
    this.api.ajustar(c.id).subscribe({
      next: () => {
        this.mensaje.set(`Ajuste aprobado: ${c.unidadCodigo} ahora tiene ${c.bultosFisicos} bultos.`);
        this.cargar();
      },
      error: (e) => this.error.set(mensajeError(e)),
    });
  }

  protected buscar(): void {
    this.pagina.set(0);
    this.cargar();
  }

  protected cambiarPagina(e: PageEvent): void {
    this.pagina.set(e.pageIndex);
    this.tamano = e.pageSize;
    this.cargar();
  }

  private cargar(): void {
    this.api.listar(this.estado(), this.pagina(), this.tamano).subscribe({
      next: (p) => {
        this.filas.set(p.content);
        this.total.set(p.totalElements);
      },
      error: (e) => this.error.set(mensajeError(e)),
    });
  }
}
