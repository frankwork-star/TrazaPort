import { Component, OnInit, afterNextRender, inject, signal, viewChild } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatPaginatorModule, PageEvent } from '@angular/material/paginator';
import { MatSelectModule } from '@angular/material/select';
import { MatTableModule } from '@angular/material/table';
import { Router, RouterLink } from '@angular/router';
import { AuthStore } from '../../core/auth.store';
import { mensajeError } from '../../core/errores';
import { etiquetaEstado } from '../../core/etiquetas';
import { InventarioService, Unidad, textoAlerta } from '../../core/inventario.service';
import { InputCodigo } from '../../shared/input-codigo';

@Component({
  selector: 'app-inventario',
  imports: [RouterLink, MatTableModule, MatPaginatorModule, MatButtonModule, MatFormFieldModule, MatSelectModule, InputCodigo],
  template: `
    <section class="pagina">
      <header class="cabecera">
        <h1>Inventario</h1>
        @if (puedeMover) { <a mat-flat-button routerLink="/movimientos">Mover unidades</a> }
      </header>

      <app-input-codigo #lector etiqueta="Buscar por código o escanear" (enviado)="buscarPorCodigo($event)" />

      <form class="filtros" (submit)="$event.preventDefault(); aplicar()">
        <mat-form-field appearance="outline">
          <mat-label>Estado operativo</mat-label>
          <mat-select [value]="operativo()" (selectionChange)="operativo.set($event.value)">
            <mat-option value="">Todos</mat-option>
            @for (e of operativos; track e) { <mat-option [value]="e">{{ etiqueta(e) }}</mat-option> }
          </mat-select>
        </mat-form-field>
        <mat-form-field appearance="outline">
          <mat-label>Estado aduanero</mat-label>
          <mat-select [value]="aduanero()" (selectionChange)="aduanero.set($event.value)">
            <mat-option value="">Todos</mat-option>
            @for (e of aduaneros; track e) { <mat-option [value]="e">{{ etiqueta(e) }}</mat-option> }
          </mat-select>
        </mat-form-field>
        <button mat-button type="submit">Filtrar</button>
        @if (verAlertas) {
          <button mat-stroked-button type="button" (click)="alternarAlertas()">
            {{ soloAlertas() ? 'Ver todo el inventario' : 'Ver alertas de permanencia' }}
          </button>
        }
      </form>

      @if (error()) { <p class="error" role="alert">{{ error() }}</p> }

      <table mat-table [dataSource]="filas()" class="tabla">
        <ng-container matColumnDef="codigo">
          <th mat-header-cell *matHeaderCellDef>Código</th>
          <td mat-cell *matCellDef="let u"><a class="codigo" [routerLink]="['/inventario', u.id]">{{ u.codigo }}</a></td>
        </ng-container>
        <ng-container matColumnDef="descripcion">
          <th mat-header-cell *matHeaderCellDef>Descripción</th>
          <td mat-cell *matCellDef="let u">{{ u.descripcion }} ({{ u.bultos }} bultos)</td>
        </ng-container>
        <ng-container matColumnDef="documento">
          <th mat-header-cell *matHeaderCellDef>Documento</th>
          <td mat-cell *matCellDef="let u">{{ u.documentoNumero ?? '—' }}</td>
        </ng-container>
        <ng-container matColumnDef="ubicacion">
          <th mat-header-cell *matHeaderCellDef>Ubicación</th>
          <td mat-cell *matCellDef="let u">{{ u.ubicacionCodigo ?? 'Sin ubicar' }}</td>
        </ng-container>
        <ng-container matColumnDef="estado">
          <th mat-header-cell *matHeaderCellDef>Estado</th>
          <td mat-cell *matCellDef="let u">{{ etiqueta(u.estadoOperativo) }} · {{ etiqueta(u.estadoAduanero) }}@if (u.estadoFisico === 'DANADO') { · Dañada }</td>
        </ng-container>
        <ng-container matColumnDef="permanencia">
          <th mat-header-cell *matHeaderCellDef>Permanencia</th>
          <td mat-cell *matCellDef="let u">
            {{ u.diasEnDeposito }} d
            @if (alerta(u); as a) { <span class="insignia" [class.critica]="u.vencida || u.nivelAlerta >= 85">{{ a }}</span> }
          </td>
        </ng-container>
        <tr mat-header-row *matHeaderRowDef="columnas"></tr>
        <tr mat-row *matRowDef="let fila; columns: columnas"></tr>
      </table>
      @if (filas().length === 0) { <p class="nota">No hay unidades que mostrar.</p> }
      @if (!soloAlertas()) {
        <mat-paginator [length]="total()" [pageSize]="tamano" [pageIndex]="pagina()" [pageSizeOptions]="[10, 20, 50]" (page)="cambiarPagina($event)" />
      }
    </section>
  `,
  styles: `
    .pagina { padding: 24px; }
    .cabecera { display: flex; justify-content: space-between; align-items: center; }
    .filtros { display: flex; gap: 12px; align-items: baseline; flex-wrap: wrap; }
    .codigo { font-family: ui-monospace, monospace; letter-spacing: .05em; font-weight: 600; }
    .insignia { margin-left: 6px; padding: 2px 8px; border-radius: 10px; border: 1px solid #8a5a00; color: #8a5a00; font-size: .85em; white-space: nowrap; }
    .insignia.critica { border-color: #b3261e; color: #b3261e; font-weight: 600; }
    .error { color: #b3261e; } .nota { opacity: .75; } .tabla { width: 100%; }
    @media (max-width: 720px) { .pagina { padding: 12px; } .tabla { display: block; overflow-x: auto; } }
  `,
})
export class Inventario implements OnInit {
  private readonly api = inject(InventarioService);
  private readonly router = inject(Router);
  private readonly auth = inject(AuthStore);
  protected readonly puedeMover = this.auth.tieneRol('OPERADOR');
  protected readonly verAlertas = this.auth.tieneRol('ADMIN', 'JEFE_OPERACIONES', 'ENCARGADO_INVENTARIO', 'ENCARGADO_DOCUMENTAL');
  protected readonly etiqueta = etiquetaEstado;
  protected readonly alerta = textoAlerta;
  protected readonly operativos = ['ALMACENADA', 'EN_INSPECCION', 'PREPARADA', 'DESPACHADA'];
  protected readonly aduaneros = ['PENDIENTE_DESTINACION', 'LIBERADA', 'RETENIDA', 'SOBRANTE_SIN_DOCUMENTO'];
  protected readonly columnas = ['codigo', 'descripcion', 'documento', 'ubicacion', 'estado', 'permanencia'];

  private readonly lector = viewChild.required<InputCodigo>('lector');
  protected readonly filas = signal<Unidad[]>([]);
  protected readonly total = signal(0);
  protected readonly pagina = signal(0);
  protected tamano = 20;
  protected readonly operativo = signal('');
  protected readonly aduanero = signal('');
  protected readonly soloAlertas = signal(false);
  protected readonly error = signal<string | null>(null);

  constructor() {
    afterNextRender(() => this.lector().enfocar());
  }

  ngOnInit(): void {
    this.cargar();
  }

  /** Un código escaneado o digitado lleva directo a la unidad. */
  protected buscarPorCodigo(codigo: string): void {
    this.api.porCodigo(codigo).subscribe({
      next: (u) => this.router.navigate(['/inventario', u.id]),
      error: (e) => {
        this.error.set(mensajeError(e));
        this.lector().enfocar();
      },
    });
  }

  protected aplicar(): void {
    this.pagina.set(0);
    this.cargar();
  }

  protected cambiarPagina(e: PageEvent): void {
    this.pagina.set(e.pageIndex);
    this.tamano = e.pageSize;
    this.cargar();
  }

  protected alternarAlertas(): void {
    this.soloAlertas.update((v) => !v);
    this.cargar();
  }

  private cargar(): void {
    this.error.set(null);
    if (this.soloAlertas()) {
      this.api.permanencia().subscribe({
        next: (lista) => {
          this.filas.set(lista);
          this.total.set(lista.length);
        },
        error: (e) => this.error.set(mensajeError(e)),
      });
      return;
    }
    this.api
      .buscar({ codigo: '', estadoOperativo: this.operativo(), estadoAduanero: this.aduanero() }, this.pagina(), this.tamano)
      .subscribe({
        next: (p) => {
          this.filas.set(p.content);
          this.total.set(p.totalElements);
        },
        error: (e) => this.error.set(mensajeError(e)),
      });
  }
}
