import { Component, OnInit, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatPaginatorModule, PageEvent } from '@angular/material/paginator';
import { MatTableModule } from '@angular/material/table';
import { RouterLink } from '@angular/router';
import { AuthStore } from '../../core/auth.store';
import { mensajeError } from '../../core/errores';
import { etiquetaEstado } from '../../core/etiquetas';
import { RecepcionResumen, RecepcionesService } from '../../core/recepciones.service';

@Component({
  selector: 'app-recepciones',
  imports: [RouterLink, DatePipe, MatTableModule, MatPaginatorModule, MatButtonModule, MatFormFieldModule, MatInputModule],
  template: `
    <section class="pagina">
      <header class="cabecera">
        <h1>Recepciones</h1>
        @if (puedeRecibir) {
          <a mat-flat-button routerLink="/recepciones/nueva">Nueva recepción</a>
        }
      </header>

      <form class="filtros" (submit)="$event.preventDefault(); buscar()">
        <mat-form-field appearance="outline">
          <mat-label>Desde</mat-label>
          <input matInput type="date" [value]="desde()" (input)="desde.set($any($event.target).value)" />
        </mat-form-field>
        <mat-form-field appearance="outline">
          <mat-label>Hasta</mat-label>
          <input matInput type="date" [value]="hasta()" (input)="hasta.set($any($event.target).value)" />
        </mat-form-field>
        <button mat-button type="submit">Buscar</button>
      </form>

      @if (error()) { <p class="error" role="alert">{{ error() }}</p> }

      <table mat-table [dataSource]="filas()" class="tabla">
        <ng-container matColumnDef="comprobante">
          <th mat-header-cell *matHeaderCellDef>Comprobante</th>
          <td mat-cell *matCellDef="let r"><a [routerLink]="['/recepciones', r.id]">{{ r.comprobante }}</a></td>
        </ng-container>
        <ng-container matColumnDef="documento">
          <th mat-header-cell *matHeaderCellDef>Documento</th>
          <td mat-cell *matCellDef="let r">{{ r.documentoNumero }}</td>
        </ng-container>
        <ng-container matColumnDef="patente">
          <th mat-header-cell *matHeaderCellDef>Patente</th>
          <td mat-cell *matCellDef="let r">{{ r.patenteCamion }}</td>
        </ng-container>
        <ng-container matColumnDef="bultos">
          <th mat-header-cell *matHeaderCellDef>Bultos</th>
          <td mat-cell *matCellDef="let r">{{ r.bultosRecibidos }}</td>
        </ng-container>
        <ng-container matColumnDef="peso">
          <th mat-header-cell *matHeaderCellDef>Peso (kg)</th>
          <td mat-cell *matCellDef="let r">{{ r.pesoRecibidoKg }}</td>
        </ng-container>
        <ng-container matColumnDef="estado">
          <th mat-header-cell *matHeaderCellDef>Estado</th>
          <td mat-cell *matCellDef="let r">{{ etiqueta(r.estado) }}@if (r.origen === 'DIFERIDO') { ({{ etiqueta(r.origen) }}) }</td>
        </ng-container>
        <ng-container matColumnDef="fecha">
          <th mat-header-cell *matHeaderCellDef>Fecha</th>
          <td mat-cell *matCellDef="let r">{{ r.fechaHoraEvento | date: 'dd-MM-yyyy HH:mm' }}</td>
        </ng-container>
        <tr mat-header-row *matHeaderRowDef="columnas"></tr>
        <tr mat-row *matRowDef="let fila; columns: columnas"></tr>
      </table>
      @if (filas().length === 0) { <p class="nota">No hay recepciones en el período.</p> }
      <mat-paginator [length]="total()" [pageSize]="tamano" [pageIndex]="pagina()" [pageSizeOptions]="[10, 20, 50]" (page)="cambiarPagina($event)" />
    </section>
  `,
  styles: `
    .pagina { padding: 24px; }
    .cabecera { display: flex; justify-content: space-between; align-items: center; }
    .filtros { display: flex; gap: 12px; align-items: baseline; flex-wrap: wrap; }
    .error { color: #b3261e; }
    .nota { opacity: .75; }
    .tabla { width: 100%; }
    @media (max-width: 720px) { .pagina { padding: 12px; } .tabla { display: block; overflow-x: auto; } }
  `,
})
export class Recepciones implements OnInit {
  private readonly api = inject(RecepcionesService);
  protected readonly puedeRecibir = inject(AuthStore).tieneRol('OPERADOR');
  protected readonly etiqueta = etiquetaEstado;
  protected readonly columnas = ['comprobante', 'documento', 'patente', 'bultos', 'peso', 'estado', 'fecha'];

  protected readonly filas = signal<RecepcionResumen[]>([]);
  protected readonly total = signal(0);
  protected readonly pagina = signal(0);
  protected tamano = 20;
  protected readonly desde = signal('');
  protected readonly hasta = signal('');
  protected readonly error = signal<string | null>(null);

  ngOnInit(): void {
    this.cargar();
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
    this.api.listar(this.desde(), this.hasta(), this.pagina(), this.tamano).subscribe({
      next: (p) => {
        this.filas.set(p.content);
        this.total.set(p.totalElements);
        this.error.set(null);
      },
      error: (e) => this.error.set(mensajeError(e)),
    });
  }
}
