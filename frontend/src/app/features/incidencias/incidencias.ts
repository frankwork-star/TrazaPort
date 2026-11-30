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
import { mensajeError } from '../../core/errores';
import { etiquetaEstado } from '../../core/etiquetas';
import {
  ESTADOS_INCIDENCIA, exigeDiferencia, Incidencia, IncidenciasService, resolucionValida, TIPOS_INCIDENCIA,
  TipoIncidencia,
} from '../../core/incidencias.service';
import { InventarioService, Unidad } from '../../core/inventario.service';
import { InputCodigo } from '../../shared/input-codigo';

@Component({
  selector: 'app-incidencias',
  imports: [
    RouterLink, DatePipe, FormsModule, MatPaginatorModule, MatButtonModule, MatFormFieldModule, MatInputModule,
    MatSelectModule, InputCodigo,
  ],
  template: `
    <section class="pagina">
      <header class="cabecera">
        <h1>Incidencias</h1>
        @if (puedeEscribir) {
          <button mat-flat-button type="button" (click)="formAbierto.set(!formAbierto())">
            {{ formAbierto() ? 'Cerrar formulario' : 'Nueva incidencia' }}
          </button>
        }
      </header>

      @if (formAbierto()) {
        <div class="tarjeta">
          <h2>Nueva incidencia</h2>
          <p class="nota">Una incidencia se asocia a una unidad: escanea o digita su código. Un <strong>daño</strong> deja la unidad marcada como dañada.</p>
          <app-input-codigo etiqueta="Código de la unidad" (enviado)="buscarUnidad($event)" />
          @if (unidad(); as u) {
            <p class="unidad"><strong>{{ u.codigo }}</strong> — {{ u.descripcion }} ({{ u.bultos }} bultos)</p>
            <form class="form" (submit)="$event.preventDefault(); crear(u)">
              <mat-form-field appearance="outline">
                <mat-label>Tipo</mat-label>
                <mat-select [(ngModel)]="tipo" name="tipo">
                  @for (t of tipos; track t) { <mat-option [value]="t">{{ etiqueta(t) }}</mat-option> }
                </mat-select>
              </mat-form-field>
              @if (pideDiferencia()) {
                <mat-form-field appearance="outline">
                  <mat-label>Bultos de diferencia</mat-label>
                  <input matInput type="number" min="0" [(ngModel)]="bultos" name="bultos" />
                </mat-form-field>
                <mat-form-field appearance="outline">
                  <mat-label>Kilos de diferencia</mat-label>
                  <input matInput type="number" min="0" step="0.01" [(ngModel)]="kilos" name="kilos" />
                </mat-form-field>
              }
              <mat-form-field appearance="outline" class="ancho">
                <mat-label>Descripción</mat-label>
                <textarea matInput rows="3" required minlength="5" maxlength="1000" [(ngModel)]="descripcion" name="descripcion"></textarea>
              </mat-form-field>
              <div class="acciones">
                <button mat-flat-button type="submit" [disabled]="enviando() || !formularioValido()">Registrar incidencia</button>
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
        <mat-form-field appearance="outline">
          <mat-label>Tipo</mat-label>
          <mat-select [value]="filtroTipo()" (selectionChange)="filtroTipo.set($event.value); buscar()">
            <mat-option value="">Todos</mat-option>
            @for (t of tipos; track t) { <mat-option [value]="t">{{ etiqueta(t) }}</mat-option> }
          </mat-select>
        </mat-form-field>
      </form>

      @if (error()) { <p class="error" role="alert">{{ error() }}</p> }

      @for (i of filas(); track i.id) {
        <article class="incidencia" [class.resuelta]="i.estado === 'RESUELTA'">
          <header>
            <strong>{{ etiqueta(i.tipo) }}</strong>
            <span class="estado">{{ etiqueta(i.estado) }}</span>
            <span class="meta">{{ i.creadoEn | date: 'dd-MM-yyyy HH:mm' }} · {{ i.detectadaPor }}</span>
          </header>
          <p>{{ i.descripcion }}</p>
          <p class="meta">
            @if (i.unidadId) { Unidad <a [routerLink]="['/inventario', i.unidadId]">{{ i.unidadCodigo }}</a> }
            @if (i.documentoNumero) { · Documento {{ i.documentoNumero }} }
            @if (i.recepcionId) { · <a [routerLink]="['/recepciones', i.recepcionId]">Recepción</a> }
            @if (i.bultosDiferencia !== null) { · Diferencia: {{ i.bultosDiferencia }} bultos }
            @if (i.kilosDiferencia !== null) { · {{ i.kilosDiferencia }} kg }
          </p>
          @if (i.resolucion) { <p class="resolucion"><strong>Resolución:</strong> {{ i.resolucion }} ({{ i.cerradaEn | date: 'dd-MM-yyyy HH:mm' }})</p> }

          @if (puedeEscribir && i.estado !== 'RESUELTA') {
            <div class="acciones">
              @if (i.estado === 'ABIERTA') {
                <button mat-stroked-button type="button" (click)="investigar(i)">Pasar a investigación</button>
              }
              <button mat-stroked-button type="button" (click)="abrirCierre(i.id)">Resolver…</button>
            </div>
            @if (cerrando() === i.id) {
              <form class="form" (submit)="$event.preventDefault(); cerrar(i)">
                <mat-form-field appearance="outline" class="ancho">
                  <mat-label>Resolución (obligatoria)</mat-label>
                  <textarea matInput rows="3" maxlength="1000" [(ngModel)]="resolucion" name="resolucion"></textarea>
                  <mat-hint>Mínimo 10 caracteres: qué se hizo para resolverla.</mat-hint>
                </mat-form-field>
                <div class="acciones">
                  <button mat-flat-button type="submit" [disabled]="!resolucionOk()">Cerrar incidencia</button>
                  <button mat-button type="button" (click)="cerrando.set(null)">Cancelar</button>
                </div>
              </form>
            }
          }
        </article>
      }
      @if (filas().length === 0) { <p class="nota">No hay incidencias que mostrar.</p> }
      <mat-paginator [length]="total()" [pageSize]="tamano" [pageIndex]="pagina()" [pageSizeOptions]="[10, 20, 50]" (page)="cambiarPagina($event)" />
    </section>
  `,
  styles: `
    .pagina { padding: 24px; } .cabecera { display: flex; justify-content: space-between; align-items: center; }
    .tarjeta, .incidencia { border: 1px solid #c8c8c8; border-radius: 8px; padding: 16px; margin-bottom: 16px; }
    .incidencia.resuelta { opacity: .8; } .incidencia header { display: flex; gap: 12px; align-items: baseline; flex-wrap: wrap; }
    .estado { border: 1px solid currentColor; border-radius: 12px; padding: 0 8px; font-size: .85em; }
    .meta { opacity: .75; font-size: .9em; } .form { display: flex; flex-wrap: wrap; gap: 12px; align-items: flex-start; }
    .ancho { flex: 1 1 100%; } .acciones { display: flex; gap: 8px; margin-top: 8px; flex-wrap: wrap; }
    .error { color: #b3261e; } .ok { color: #1b6e2d; } .nota { opacity: .75; }
    @media (max-width: 720px) { .pagina { padding: 12px; } }
  `,
})
export class IncidenciasPagina implements OnInit {
  private readonly api = inject(IncidenciasService);
  private readonly inventario = inject(InventarioService);
  protected readonly puedeEscribir = inject(AuthStore).tieneRol('JEFE_OPERACIONES', 'ENCARGADO_INVENTARIO', 'ENCARGADO_DOCUMENTAL', 'OPERADOR');
  protected readonly etiqueta = etiquetaEstado;
  protected readonly tipos = TIPOS_INCIDENCIA;
  protected readonly estados = ESTADOS_INCIDENCIA;

  protected readonly filas = signal<Incidencia[]>([]);
  protected readonly total = signal(0);
  protected readonly pagina = signal(0);
  protected tamano = 20;
  protected readonly estado = signal('');
  protected readonly filtroTipo = signal('');
  protected readonly error = signal<string | null>(null);
  protected readonly mensaje = signal<string | null>(null);

  protected readonly formAbierto = signal(false);
  protected readonly unidad = signal<Unidad | null>(null);
  protected readonly enviando = signal(false);
  protected readonly errorForm = signal<string | null>(null);
  protected tipo: TipoIncidencia = 'DANO';
  protected descripcion = '';
  protected bultos: number | null = null;
  protected kilos: number | null = null;

  protected readonly cerrando = signal<string | null>(null);
  protected resolucion = '';

  ngOnInit(): void {
    this.cargar();
  }

  protected pideDiferencia(): boolean {
    return exigeDiferencia(this.tipo);
  }

  protected formularioValido(): boolean {
    const diferenciaOk = !this.pideDiferencia() || this.bultos !== null || this.kilos !== null;
    return this.descripcion.trim().length >= 5 && diferenciaOk;
  }

  protected resolucionOk(): boolean {
    return resolucionValida(this.resolucion);
  }

  protected buscarUnidad(codigo: string): void {
    this.errorForm.set(null);
    this.inventario.porCodigo(codigo).subscribe({
      next: (u) => this.unidad.set(u),
      error: (e) => {
        this.unidad.set(null);
        this.errorForm.set(mensajeError(e));
      },
    });
  }

  protected crear(u: Unidad): void {
    this.enviando.set(true);
    this.errorForm.set(null);
    this.api
      .crear({
        tipo: this.tipo,
        descripcion: this.descripcion.trim(),
        unidadId: u.id,
        recepcionId: null,
        documentoId: null,
        bultosDiferencia: this.pideDiferencia() ? this.bultos : null,
        kilosDiferencia: this.pideDiferencia() ? this.kilos : null,
      })
      .subscribe({
        next: () => {
          this.enviando.set(false);
          this.mensaje.set(`Incidencia registrada para ${u.codigo}.`);
          this.unidad.set(null);
          this.descripcion = '';
          this.bultos = null;
          this.kilos = null;
          this.formAbierto.set(false);
          this.buscar();
        },
        error: (e) => {
          this.enviando.set(false);
          this.errorForm.set(mensajeError(e));
        },
      });
  }

  protected investigar(i: Incidencia): void {
    this.api.investigar(i.id).subscribe({ next: () => this.cargar(), error: (e) => this.error.set(mensajeError(e)) });
  }

  protected abrirCierre(id: string): void {
    this.resolucion = '';
    this.cerrando.set(id);
  }

  protected cerrar(i: Incidencia): void {
    this.api.cerrar(i.id, this.resolucion.trim()).subscribe({
      next: () => {
        this.cerrando.set(null);
        this.mensaje.set('Incidencia resuelta.');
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
    this.api.listar(this.estado(), this.filtroTipo(), this.pagina(), this.tamano).subscribe({
      next: (p) => {
        this.filas.set(p.content);
        this.total.set(p.totalElements);
        this.error.set(null);
      },
      error: (e) => this.error.set(mensajeError(e)),
    });
  }
}
