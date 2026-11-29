import { Component, OnInit, inject, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSnackBar } from '@angular/material/snack-bar';
import { MatTableModule } from '@angular/material/table';
import { AuthStore } from '../../core/auth.store';
import { ParametrosService } from '../../core/catalogos.service';
import { mensajeError } from '../../core/errores';
import { Parametro } from '../../core/models';

@Component({
  selector: 'app-parametros',
  imports: [MatTableModule, MatButtonModule, MatFormFieldModule, MatInputModule],
  template: `
    <section class="pagina">
      <h1>Parámetros</h1>
      @if (!puedeEditar) {
        <p class="nota">Solo el administrador puede modificar los parámetros.</p>
      }
      <table mat-table [dataSource]="parametros()" class="tabla">
        <ng-container matColumnDef="clave">
          <th mat-header-cell *matHeaderCellDef>Parámetro</th>
          <td mat-cell *matCellDef="let p">
            <strong>{{ p.clave }}</strong>
            <div class="desc">{{ p.descripcion }}</div>
          </td>
        </ng-container>
        <ng-container matColumnDef="valor">
          <th mat-header-cell *matHeaderCellDef>Valor</th>
          <td mat-cell *matCellDef="let p">
            @if (puedeEditar) {
              <mat-form-field appearance="outline" class="campo subsize">
                <mat-label>Valor</mat-label>
                <input matInput #entrada [value]="p.valor" (keydown.enter)="guardar(p, entrada.value)" />
              </mat-form-field>
              <button mat-flat-button type="button" (click)="guardar(p, entrada.value)">
                Guardar
              </button>
              @if (errores()[p.clave]) {
                <p class="error" role="alert">{{ errores()[p.clave] }}</p>
              }
            } @else {
              {{ p.valor }}
            }
          </td>
        </ng-container>
        <tr mat-header-row *matHeaderRowDef="columnas"></tr>
        <tr mat-row *matRowDef="let fila; columns: columnas"></tr>
      </table>
    </section>
  `,
  styles: `
    .pagina { padding: 24px; }
    .tabla { width: 100%; }
    .desc { opacity: .7; font-size: .85em; }
    .campo { width: 180px; margin-right: 8px; }
    .error { color: #b3261e; margin: 0; }
    .nota { opacity: .8; }
    td { padding-top: 8px; padding-bottom: 8px; }
    @media (max-width: 720px) { .pagina { padding: 12px; } .tabla { display: block; overflow-x: auto; } }
  `,
})
export class Parametros implements OnInit {
  private readonly servicio = inject(ParametrosService);
  private readonly aviso = inject(MatSnackBar);
  protected readonly puedeEditar = inject(AuthStore).tieneRol('ADMIN');

  protected readonly columnas = ['clave', 'valor'];
  protected readonly parametros = signal<Parametro[]>([]);
  protected readonly errores = signal<Record<string, string>>({});

  ngOnInit(): void {
    this.cargar();
  }

  protected guardar(p: Parametro, valor: string): void {
    const nuevo = valor.trim();
    if (nuevo === '' || nuevo === p.valor) return;
    this.errores.update((e) => ({ ...e, [p.clave]: '' }));
    this.servicio.actualizar(p.clave, nuevo).subscribe({
      next: () => {
        this.aviso.open(`${p.clave} actualizado.`, 'Cerrar', { duration: 3000 });
        this.cargar();
      },
      error: (e: unknown) => this.errores.update((m) => ({ ...m, [p.clave]: mensajeError(e) })),
    });
  }

  private cargar(): void {
    this.servicio.listar().subscribe({
      next: (lista) => this.parametros.set(lista),
      error: (e: unknown) => this.aviso.open(mensajeError(e), 'Cerrar', { duration: 6000 }),
    });
  }
}
