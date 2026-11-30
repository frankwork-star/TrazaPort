import { Component, OnInit, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatPaginatorModule, PageEvent } from '@angular/material/paginator';
import { MatSelectModule } from '@angular/material/select';
import { MatTableModule } from '@angular/material/table';
import { RouterLink } from '@angular/router';
import { AuthStore } from '../../core/auth.store';
import { Despacho, DespachosService } from '../../core/despachos.service';
import { mensajeError } from '../../core/errores';
import { etiquetaEstado } from '../../core/etiquetas';

@Component({
  selector: 'app-despachos',
  imports: [RouterLink, DatePipe, MatTableModule, MatPaginatorModule, MatButtonModule, MatFormFieldModule, MatSelectModule],
  template: `
    <section class="pagina">
      <header class="cabecera">
        <h1>Despachos</h1>
        @if (puedeSolicitar) { <a mat-flat-button routerLink="/despachos/nuevo">Nuevo despacho</a> }
      </header>

      <form class="filtros" (submit)="$event.preventDefault(); buscar()">
        <mat-form-field appearance="outline">
          <mat-label>Estado</mat-label>
          <mat-select [value]="estado()" (selectionChange)="estado.set($event.value); buscar()">
            <mat-option value="">Todos</mat-option>
            @for (e of estados; track e) { <mat-option [value]="e">{{ etiqueta(e) }}</mat-option> }
          </mat-select>
        </mat-form-field>
      </form>

      @if (error()) { <p class="error" role="alert">{{ error() }}</p> }

      <table mat-table [dataSource]="filas()" class="tabla">
        <ng-container matColumnDef="numero">
          <th mat-header-cell *matHeaderCellDef>Número</th>
          <td mat-cell *matCellDef="let d"><a [routerLink]="['/despachos', d.id]">{{ d.numero }}</a></td>
        </ng-container>
        <ng-container matColumnDef="cliente">
          <th mat-header-cell *matHeaderCellDef>Cliente</th>
          <td mat-cell *matCellDef="let d">{{ d.clienteNombre }}</td>
        </ng-container>
        <ng-container matColumnDef="estado">
          <th mat-header-cell *matHeaderCellDef>Estado</th>
          <td mat-cell *matCellDef="let d">{{ etiqueta(d.estado) }}</td>
        </ng-container>
        <ng-container matColumnDef="ref">
          <th mat-header-cell *matHeaderCellDef>Referencia</th>
          <td mat-cell *matCellDef="let d">{{ d.documentoRef ?? '—' }}</td>
        </ng-container>
        <ng-container matColumnDef="fecha">
          <th mat-header-cell *matHeaderCellDef>Solicitado</th>
          <td mat-cell *matCellDef="let d">{{ d.creadoEn | date: 'dd-MM-yyyy HH:mm' }}</td>
        </ng-container>
        <tr mat-header-row *matHeaderRowDef="columnas"></tr>
        <tr mat-row *matRowDef="let fila; columns: columnas"></tr>
      </table>
      @if (filas().length === 0) { <p class="nota">No hay despachos que mostrar.</p> }
      <mat-paginator [length]="total()" [pageSize]="tamano" [pageIndex]="pagina()" [pageSizeOptions]="[10, 20, 50]" (page)="cambiarPagina($event)" />
    </section>
  `,
  styles: `
    .pagina { padding: 24px; }
    .cabecera { display: flex; justify-content: space-between; align-items: center; }
    .error { color: #b3261e; } .nota { opacity: .75; } .tabla { width: 100%; }
    @media (max-width: 720px) { .pagina { padding: 12px; } .tabla { display: block; overflow-x: auto; } }
  `,
})
export class Despachos implements OnInit {
  private readonly api = inject(DespachosService);
  protected readonly puedeSolicitar = inject(AuthStore).tieneRol('JEFE_OPERACIONES', 'ENCARGADO_DOCUMENTAL', 'OPERADOR', 'CLIENTE');
  protected readonly etiqueta = etiquetaEstado;
  protected readonly estados = ['SOLICITADO', 'BLOQUEADO', 'VALIDADO', 'EJECUTADO', 'CANCELADO'];
  protected readonly columnas = ['numero', 'cliente', 'estado', 'ref', 'fecha'];
  protected readonly filas = signal<Despacho[]>([]);
  protected readonly total = signal(0);
  protected readonly pagina = signal(0);
  protected tamano = 20;
  protected readonly estado = signal('');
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
    this.api.listar(this.estado(), this.pagina(), this.tamano).subscribe({
      next: (p) => {
        this.filas.set(p.content);
        this.total.set(p.totalElements);
        this.error.set(null);
      },
      error: (e) => this.error.set(mensajeError(e)),
    });
  }
}
