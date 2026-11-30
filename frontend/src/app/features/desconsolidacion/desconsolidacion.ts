import { Component, OnInit, inject, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatPaginatorModule, PageEvent } from '@angular/material/paginator';
import { MatTableModule } from '@angular/material/table';
import { RouterLink } from '@angular/router';
import { CODIGO_DIFERENCIA, DesconsolidacionService, resumenDesconsolidacion } from '../../core/desconsolidacion.service';
import { ContenedoresService } from '../../core/documentos.service';
import { codigoError, mensajeError } from '../../core/errores';
import { Contenedor } from '../../core/models';

@Component({
  selector: 'app-desconsolidacion',
  imports: [RouterLink, MatTableModule, MatPaginatorModule, MatButtonModule],
  template: `
    <section class="pagina">
      <h1>Desconsolidación</h1>
      <p class="nota">
        Contenedores recibidos y pendientes de desconsolidar. Al desconsolidar, el sistema compara los bultos realmente
        recibidos en el contenedor con los declarados en su documento. Si no coinciden, debes confirmar y se abre una
        incidencia de faltante o sobrante.
      </p>

      @if (resultado()) { <p class="ok" role="status">{{ resultado() }}</p> }
      @if (error()) { <p class="error" role="alert">{{ error() }}</p> }

      @if (pendiente(); as p) {
        <div class="aviso" role="alertdialog" aria-label="Confirmar diferencia">
          <p>{{ p.mensaje }}</p>
          <div class="acciones">
            <button mat-flat-button type="button" [disabled]="enviando()" (click)="ejecutar(p.contenedor, true)">
              Confirmar y abrir incidencia
            </button>
            <button mat-button type="button" (click)="pendiente.set(null)">Cancelar</button>
          </div>
        </div>
      }

      <table mat-table [dataSource]="filas()" class="tabla">
        <ng-container matColumnDef="numero">
          <th mat-header-cell *matHeaderCellDef>Contenedor</th>
          <td mat-cell *matCellDef="let c">{{ c.numero }}</td>
        </ng-container>
        <ng-container matColumnDef="documento">
          <th mat-header-cell *matHeaderCellDef>Documento</th>
          <td mat-cell *matCellDef="let c"><a [routerLink]="['/documentos', c.documentoId]">{{ c.documentoNumero }}</a></td>
        </ng-container>
        <ng-container matColumnDef="sello">
          <th mat-header-cell *matHeaderCellDef>Sello</th>
          <td mat-cell *matCellDef="let c">{{ c.sello ?? '—' }}</td>
        </ng-container>
        <ng-container matColumnDef="accion">
          <th mat-header-cell *matHeaderCellDef></th>
          <td mat-cell *matCellDef="let c">
            <button mat-stroked-button type="button" [disabled]="enviando()" (click)="ejecutar(c, false)">Desconsolidar</button>
          </td>
        </ng-container>
        <tr mat-header-row *matHeaderRowDef="columnas"></tr>
        <tr mat-row *matRowDef="let fila; columns: columnas"></tr>
      </table>
      @if (filas().length === 0) { <p class="nota">No hay contenedores recibidos pendientes de desconsolidar.</p> }
      <mat-paginator [length]="total()" [pageSize]="tamano" [pageIndex]="pagina()" [pageSizeOptions]="[10, 20, 50]" (page)="cambiarPagina($event)" />
    </section>
  `,
  styles: `
    .pagina { padding: 24px; } .tabla { width: 100%; } .nota { opacity: .75; }
    .error { color: #b3261e; } .ok { color: #1b6e2d; }
    .aviso { border: 1px solid #b26a00; border-radius: 8px; padding: 12px 16px; margin-bottom: 16px; }
    .acciones { display: flex; gap: 8px; }
    @media (max-width: 720px) { .pagina { padding: 12px; } .tabla { display: block; overflow-x: auto; } }
  `,
})
export class Desconsolidacion implements OnInit {
  private readonly contenedores = inject(ContenedoresService);
  private readonly api = inject(DesconsolidacionService);

  protected readonly columnas = ['numero', 'documento', 'sello', 'accion'];
  protected readonly filas = signal<Contenedor[]>([]);
  protected readonly total = signal(0);
  protected readonly pagina = signal(0);
  protected tamano = 20;
  protected readonly enviando = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly resultado = signal<string | null>(null);
  protected readonly pendiente = signal<{ contenedor: Contenedor; mensaje: string } | null>(null);

  ngOnInit(): void {
    this.cargar();
  }

  protected ejecutar(c: Contenedor, confirmar: boolean): void {
    this.enviando.set(true);
    this.error.set(null);
    this.resultado.set(null);
    this.api.desconsolidar(c.id, confirmar, null).subscribe({
      next: (r) => {
        this.enviando.set(false);
        this.pendiente.set(null);
        this.resultado.set(resumenDesconsolidacion(r));
        this.cargar();
      },
      error: (e) => {
        this.enviando.set(false);
        if (codigoError(e) === CODIGO_DIFERENCIA) {
          this.pendiente.set({ contenedor: c, mensaje: mensajeError(e) });
        } else {
          this.pendiente.set(null);
          this.error.set(mensajeError(e));
        }
      },
    });
  }

  protected cambiarPagina(e: PageEvent): void {
    this.pagina.set(e.pageIndex);
    this.tamano = e.pageSize;
    this.cargar();
  }

  private cargar(): void {
    this.contenedores.listar('', 'RECIBIDO', this.pagina(), this.tamano).subscribe({
      next: (p) => {
        this.filas.set(p.content);
        this.total.set(p.totalElements);
      },
      error: (e) => this.error.set(mensajeError(e)),
    });
  }
}
