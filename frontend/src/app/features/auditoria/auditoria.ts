import { DatePipe } from '@angular/common';
import { Component, OnInit, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatPaginatorModule, PageEvent } from '@angular/material/paginator';
import { MatSnackBar } from '@angular/material/snack-bar';
import { MatTableModule } from '@angular/material/table';
import { mensajeError } from '../../core/errores';
import { AuditoriaRegistro } from '../../core/models';
import { AuditoriaService } from '../../core/usuarios.service';

@Component({
  selector: 'app-auditoria',
  imports: [DatePipe, ReactiveFormsModule, MatTableModule, MatPaginatorModule, MatButtonModule, MatFormFieldModule, MatInputModule],
  template: `
    <section class="pagina">
      <h1>Auditoría</h1>
      <form class="filtros" [formGroup]="form" (ngSubmit)="buscar()">
        <mat-form-field appearance="outline">
          <mat-label>Entidad</mat-label>
          <input matInput formControlName="entidad" placeholder="usuario" />
        </mat-form-field>
        <mat-form-field appearance="outline">
          <mat-label>Acción</mat-label>
          <input matInput formControlName="accion" placeholder="LOGIN_FALLIDO" />
        </mat-form-field>
        <mat-form-field appearance="outline">
          <mat-label>Desde</mat-label>
          <input matInput type="date" formControlName="desde" />
        </mat-form-field>
        <mat-form-field appearance="outline">
          <mat-label>Hasta</mat-label>
          <input matInput type="date" formControlName="hasta" />
        </mat-form-field>
        <button mat-flat-button type="submit">Filtrar</button>
      </form>

      <table mat-table [dataSource]="filas()" class="tabla">
        <ng-container matColumnDef="fecha">
          <th mat-header-cell *matHeaderCellDef>Fecha</th>
          <td mat-cell *matCellDef="let f">{{ f.fechaHora | date: 'dd-MM-yyyy HH:mm:ss' }}</td>
        </ng-container>
        <ng-container matColumnDef="usuario">
          <th mat-header-cell *matHeaderCellDef>Usuario</th>
          <td mat-cell *matCellDef="let f">{{ f.usuarioEmail ?? 'sistema' }}</td>
        </ng-container>
        <ng-container matColumnDef="accion">
          <th mat-header-cell *matHeaderCellDef>Acción</th>
          <td mat-cell *matCellDef="let f">{{ f.accion }}</td>
        </ng-container>
        <ng-container matColumnDef="entidad">
          <th mat-header-cell *matHeaderCellDef>Entidad</th>
          <td mat-cell *matCellDef="let f">{{ f.entidad }} {{ f.entidadId ? '· ' + f.entidadId.slice(0, 8) : '' }}</td>
        </ng-container>
        <ng-container matColumnDef="ip">
          <th mat-header-cell *matHeaderCellDef>IP</th>
          <td mat-cell *matCellDef="let f">{{ f.ipOrigen ?? '—' }}</td>
        </ng-container>
        <ng-container matColumnDef="detalle">
          <th mat-header-cell *matHeaderCellDef>Detalle</th>
          <td mat-cell *matCellDef="let f">
            @if (f.valorAnterior || f.valorNuevo) {
              <button mat-button type="button" (click)="alternar(f)">{{ abierto() === f.id ? 'Ocultar' : 'Ver' }}</button>
            }
          </td>
        </ng-container>
        <tr mat-header-row *matHeaderRowDef="columnas"></tr>
        <tr mat-row *matRowDef="let fila; columns: columnas"></tr>
      </table>

      @if (detalle(); as d) {
        <div class="detalle">
          <div><h3>Antes</h3><pre>{{ d.valorAnterior ?? '—' }}</pre></div>
          <div><h3>Después</h3><pre>{{ d.valorNuevo ?? '—' }}</pre></div>
        </div>
      }

      <mat-paginator [length]="total()" [pageSize]="tamano" [pageIndex]="pagina()" [pageSizeOptions]="[20, 50, 100]" (page)="cambiarPagina($event)" />
    </section>
  `,
  styles: `
    .pagina { padding: 24px; }
    .filtros { display: flex; flex-wrap: wrap; gap: 12px; align-items: baseline; }
    .tabla { width: 100%; }
    .detalle { display: grid; grid-template-columns: 1fr 1fr; gap: 16px; margin: 12px 0; }
    pre { white-space: pre-wrap; word-break: break-word; background: rgba(127,127,127,.12); padding: 8px; border-radius: 6px; }
    @media (max-width: 720px) { .pagina { padding: 12px; } .tabla { display: block; overflow-x: auto; } .detalle { grid-template-columns: 1fr; } }
  `,
})
export class Auditoria implements OnInit {
  private readonly servicio = inject(AuditoriaService);
  private readonly aviso = inject(MatSnackBar);
  private readonly fb = inject(FormBuilder);

  protected readonly columnas = ['fecha', 'usuario', 'accion', 'entidad', 'ip', 'detalle'];
  protected readonly filas = signal<AuditoriaRegistro[]>([]);
  protected readonly total = signal(0);
  protected readonly pagina = signal(0);
  protected tamano = 20;
  protected readonly abierto = signal<number | null>(null);
  protected readonly detalle = signal<AuditoriaRegistro | null>(null);

  protected readonly form = this.fb.nonNullable.group({ entidad: [''], accion: [''], desde: [''], hasta: [''] });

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

  protected alternar(f: AuditoriaRegistro): void {
    const cerrar = this.abierto() === f.id;
    this.abierto.set(cerrar ? null : f.id);
    this.detalle.set(cerrar ? null : f);
  }

  private cargar(): void {
    const v = this.form.getRawValue();
    this.servicio
      .listar({
        entidad: v.entidad,
        accion: v.accion,
        // Fechas locales (día completo): "hasta" es exclusivo, por eso se suma un día.
        desde: v.desde ? new Date(`${v.desde}T00:00:00`).toISOString() : undefined,
        hasta: v.hasta ? new Date(new Date(`${v.hasta}T00:00:00`).getTime() + 86_400_000).toISOString() : undefined,
        page: this.pagina(),
        size: this.tamano,
      })
      .subscribe({
        next: (p) => {
          this.filas.set(p.content);
          this.total.set(p.totalElements);
          this.abierto.set(null);
          this.detalle.set(null);
        },
        error: (e: unknown) => this.aviso.open(mensajeError(e), 'Cerrar', { duration: 6000 }),
      });
  }
}
