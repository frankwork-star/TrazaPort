import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { mensajeError } from '../../core/errores';
import { etiquetaEstado } from '../../core/etiquetas';
import {
  DefinicionInforme, formatearCelda, INFORMES, InformeId, rangoValido, ReportesService,
} from '../../core/reportes.service';

@Component({
  selector: 'app-reportes',
  imports: [FormsModule, MatButtonModule, MatFormFieldModule, MatInputModule, MatSelectModule],
  template: `
    <section class="pagina">
      <h1>Informes</h1>
      <p class="nota">Consulta en pantalla o descarga el CSV (separado por «;», se abre directo en Excel). Cada descarga queda registrada en la auditoría.</p>

      <form class="filtros" (submit)="$event.preventDefault(); consultar()">
        <mat-form-field appearance="outline">
          <mat-label>Informe</mat-label>
          <mat-select [(ngModel)]="informeId" name="informe" (selectionChange)="cambiarInforme()">
            @for (i of informes; track i.id) { <mat-option [value]="i.id">{{ i.titulo }}</mat-option> }
          </mat-select>
        </mat-form-field>
        <mat-form-field appearance="outline">
          <mat-label>Desde</mat-label>
          <input matInput type="date" [(ngModel)]="desde" name="desde" />
        </mat-form-field>
        <mat-form-field appearance="outline">
          <mat-label>Hasta</mat-label>
          <input matInput type="date" [(ngModel)]="hasta" name="hasta" />
        </mat-form-field>
        <div class="acciones">
          <button mat-flat-button type="submit" [disabled]="cargando() || !rangoOk()">Consultar</button>
          <button mat-stroked-button type="button" [disabled]="cargando() || !rangoOk()" (click)="descargar()">Descargar CSV</button>
        </div>
      </form>
      @if (!rangoOk()) { <p class="error" role="alert">«Desde» no puede ser posterior a «Hasta».</p> }
      <p class="nota">{{ definicion().descripcion }}</p>
      @if (error()) { <p class="error" role="alert">{{ error() }}</p> }

      @if (filas() !== null) {
        <p class="nota" role="status">{{ filas()!.length }} fila(s).</p>
        <div class="contenedor-tabla">
          <table class="tabla">
            <thead>
              <tr>@for (c of definicion().columnas; track c.campo) { <th scope="col">{{ c.titulo }}</th> }</tr>
            </thead>
            <tbody>
              @for (f of filas(); track $index) {
                <tr>@for (c of definicion().columnas; track c.campo) { <td>{{ celda(f[c.campo], c.campo) }}</td> }</tr>
              }
            </tbody>
          </table>
        </div>
        @if (filas()!.length === 0) { <p class="nota">Sin resultados para los filtros elegidos.</p> }
      }
    </section>
  `,
  styles: `
    .pagina { padding: 24px; } .filtros { display: flex; flex-wrap: wrap; gap: 12px; align-items: flex-start; }
    .acciones { display: flex; gap: 8px; align-items: center; height: 56px; }
    .contenedor-tabla { overflow-x: auto; } .tabla { border-collapse: collapse; width: 100%; }
    .tabla th, .tabla td { border-bottom: 1px solid #c8c8c8; padding: 8px 12px; text-align: left; }
    .nota { opacity: .75; } .error { color: #b3261e; }
    @media (max-width: 720px) { .pagina { padding: 12px; } }
  `,
})
export class Reportes {
  private readonly api = inject(ReportesService);
  protected readonly informes = INFORMES;
  protected informeId: InformeId = 'faltantes-sobrantes';
  protected desde = '';
  protected hasta = '';
  protected readonly filas = signal<Record<string, unknown>[] | null>(null);
  protected readonly cargando = signal(false);
  protected readonly error = signal<string | null>(null);

  protected definicion(): DefinicionInforme {
    return this.informes.find((i) => i.id === this.informeId) ?? this.informes[0];
  }

  protected rangoOk(): boolean {
    return rangoValido(this.desde, this.hasta);
  }

  protected celda(valor: unknown, campo: string): string {
    return campo === 'estadoOperativo' && typeof valor === 'string' ? etiquetaEstado(valor) : formatearCelda(valor);
  }

  protected cambiarInforme(): void {
    this.filas.set(null);
    this.error.set(null);
  }

  protected consultar(): void {
    this.cargando.set(true);
    this.error.set(null);
    this.api.consultar(this.informeId, this.desde, this.hasta).subscribe({
      next: (f) => {
        this.cargando.set(false);
        this.filas.set(f);
      },
      error: (e) => {
        this.cargando.set(false);
        this.error.set(mensajeError(e));
      },
    });
  }

  protected descargar(): void {
    this.cargando.set(true);
    this.error.set(null);
    this.api.csv(this.informeId, this.desde, this.hasta).subscribe({
      next: (blob) => {
        this.cargando.set(false);
        const url = URL.createObjectURL(blob);
        const a = document.createElement('a');
        a.href = url;
        a.download = `${this.informeId}.csv`;
        a.click();
        URL.revokeObjectURL(url);
      },
      error: (e) => {
        this.cargando.set(false);
        this.error.set('No se pudo descargar el CSV. Revisa el rango de fechas e inténtalo de nuevo.');
        void e;
      },
    });
  }
}
