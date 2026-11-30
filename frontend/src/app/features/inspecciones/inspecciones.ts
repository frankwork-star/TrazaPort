import { Component, OnInit, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatPaginatorModule, PageEvent } from '@angular/material/paginator';
import { MatSelectModule } from '@angular/material/select';
import { MatTableModule } from '@angular/material/table';
import { RouterLink } from '@angular/router';
import { AuthStore } from '../../core/auth.store';
import { mensajeError } from '../../core/errores';
import { etiquetaEstado } from '../../core/etiquetas';
import { InventarioService, Unidad } from '../../core/inventario.service';
import {
  coherente, Inspeccion, InspeccionesService, ORGANISMOS, Organismo, RESULTADOS, ResultadoInspeccion,
  resultadoSugerido, TipoInspeccion, TIPOS_INSPECCION,
} from '../../core/inspecciones.service';
import { InputCodigo } from '../../shared/input-codigo';

@Component({
  selector: 'app-inspecciones',
  imports: [
    RouterLink, DatePipe, FormsModule, MatTableModule, MatPaginatorModule, MatButtonModule, MatFormFieldModule,
    MatInputModule, MatSelectModule, InputCodigo,
  ],
  template: `
    <section class="pagina">
      <h1>Inspecciones</h1>

      @if (puedeRegistrar) {
        <div class="tarjeta">
          <h2>Registrar inspección</h2>
          <p class="nota">Escanea o digita el código de la unidad. Una <strong>retención</strong> deja la unidad retenida (no se puede despachar)
            y una <strong>liberación</strong> la deja liberada.</p>
          <app-input-codigo etiqueta="Código de la unidad" (enviado)="buscarUnidad($event)" />

          @if (unidad(); as u) {
            <p class="unidad">
              <strong><a [routerLink]="['/inventario', u.id]">{{ u.codigo }}</a></strong> — {{ u.descripcion }} ·
              aduanero: {{ etiqueta(u.estadoAduanero) }} · operativo: {{ etiqueta(u.estadoOperativo) }}
            </p>
            <form class="form" (submit)="$event.preventDefault(); registrar(u)">
              <mat-form-field appearance="outline">
                <mat-label>Organismo</mat-label>
                <mat-select [(ngModel)]="organismo" name="organismo">
                  @for (o of organismos; track o) { <mat-option [value]="o">{{ o }}</mat-option> }
                </mat-select>
              </mat-form-field>
              <mat-form-field appearance="outline">
                <mat-label>Tipo</mat-label>
                <mat-select [ngModel]="tipo" (ngModelChange)="cambiarTipo($event)" name="tipo">
                  @for (t of tipos; track t) { <mat-option [value]="t">{{ etiqueta(t) }}</mat-option> }
                </mat-select>
              </mat-form-field>
              <mat-form-field appearance="outline">
                <mat-label>Resultado</mat-label>
                <mat-select [(ngModel)]="resultado" name="resultado">
                  @for (r of resultados; track r) { <mat-option [value]="r">{{ etiqueta(r) }}</mat-option> }
                </mat-select>
              </mat-form-field>
              <mat-form-field appearance="outline">
                <mat-label>Referencia del acta (opcional)</mat-label>
                <input matInput [(ngModel)]="documentoRef" name="documentoRef" maxlength="60" />
              </mat-form-field>
              <mat-form-field appearance="outline" class="ancho">
                <mat-label>Observaciones (opcional)</mat-label>
                <textarea matInput rows="2" [(ngModel)]="observaciones" name="observaciones" maxlength="500"></textarea>
              </mat-form-field>
              @if (!esCoherente()) {
                <p class="error" role="alert">Un tipo {{ etiqueta(tipo) }} requiere el resultado {{ etiqueta(resultadoEsperado()) }}.</p>
              }
              <div class="acciones">
                <button mat-flat-button type="submit" [disabled]="enviando() || !esCoherente()">Registrar</button>
                <button mat-button type="button" (click)="limpiar()">Cancelar</button>
              </div>
            </form>
          }
          @if (mensaje()) { <p class="ok" role="status">{{ mensaje() }}</p> }
          @if (errorForm()) { <p class="error" role="alert">{{ errorForm() }}</p> }
        </div>
      }

      <form class="filtros" (submit)="$event.preventDefault()">
        <mat-form-field appearance="outline">
          <mat-label>Resultado</mat-label>
          <mat-select [value]="filtro()" (selectionChange)="filtro.set($event.value); buscar()">
            <mat-option value="">Todos</mat-option>
            @for (r of resultados; track r) { <mat-option [value]="r">{{ etiqueta(r) }}</mat-option> }
          </mat-select>
        </mat-form-field>
      </form>

      @if (error()) { <p class="error" role="alert">{{ error() }}</p> }

      <table mat-table [dataSource]="filas()" class="tabla">
        <ng-container matColumnDef="fecha">
          <th mat-header-cell *matHeaderCellDef>Fecha</th>
          <td mat-cell *matCellDef="let i">{{ i.fechaHora | date: 'dd-MM-yyyy HH:mm' }}</td>
        </ng-container>
        <ng-container matColumnDef="unidad">
          <th mat-header-cell *matHeaderCellDef>Unidad</th>
          <td mat-cell *matCellDef="let i"><a [routerLink]="['/inventario', i.unidadId]">{{ i.unidadCodigo }}</a></td>
        </ng-container>
        <ng-container matColumnDef="organismo">
          <th mat-header-cell *matHeaderCellDef>Organismo</th>
          <td mat-cell *matCellDef="let i">{{ i.organismo }}</td>
        </ng-container>
        <ng-container matColumnDef="tipo">
          <th mat-header-cell *matHeaderCellDef>Tipo</th>
          <td mat-cell *matCellDef="let i">{{ etiqueta(i.tipo) }}</td>
        </ng-container>
        <ng-container matColumnDef="resultado">
          <th mat-header-cell *matHeaderCellDef>Resultado</th>
          <td mat-cell *matCellDef="let i">{{ etiqueta(i.resultado) }}</td>
        </ng-container>
        <ng-container matColumnDef="ref">
          <th mat-header-cell *matHeaderCellDef>Referencia</th>
          <td mat-cell *matCellDef="let i">{{ i.documentoRef ?? '—' }}</td>
        </ng-container>
        <ng-container matColumnDef="por">
          <th mat-header-cell *matHeaderCellDef>Registró</th>
          <td mat-cell *matCellDef="let i">{{ i.registradoPor }}</td>
        </ng-container>
        <tr mat-header-row *matHeaderRowDef="columnas"></tr>
        <tr mat-row *matRowDef="let fila; columns: columnas"></tr>
      </table>
      @if (filas().length === 0) { <p class="nota">No hay inspecciones registradas.</p> }
      <mat-paginator [length]="total()" [pageSize]="tamano" [pageIndex]="pagina()" [pageSizeOptions]="[10, 20, 50]" (page)="cambiarPagina($event)" />
    </section>
  `,
  styles: `
    .pagina { padding: 24px; } .tarjeta { border: 1px solid #c8c8c8; border-radius: 8px; padding: 16px; margin-bottom: 24px; }
    .form { display: flex; flex-wrap: wrap; gap: 12px; align-items: flex-start; } .ancho { flex: 1 1 100%; }
    .acciones { display: flex; gap: 8px; flex: 1 1 100%; }
    .error { color: #b3261e; } .ok { color: #1b6e2d; } .nota { opacity: .75; } .tabla { width: 100%; }
    @media (max-width: 720px) { .pagina { padding: 12px; } .tabla { display: block; overflow-x: auto; } }
  `,
})
export class Inspecciones implements OnInit {
  private readonly api = inject(InspeccionesService);
  private readonly inventario = inject(InventarioService);
  protected readonly puedeRegistrar = inject(AuthStore).tieneRol('ENCARGADO_DOCUMENTAL');
  protected readonly etiqueta = etiquetaEstado;
  protected readonly organismos = ORGANISMOS;
  protected readonly tipos = TIPOS_INSPECCION;
  protected readonly resultados = RESULTADOS;
  protected readonly columnas = ['fecha', 'unidad', 'organismo', 'tipo', 'resultado', 'ref', 'por'];

  protected readonly filas = signal<Inspeccion[]>([]);
  protected readonly total = signal(0);
  protected readonly pagina = signal(0);
  protected tamano = 20;
  protected readonly filtro = signal('');
  protected readonly error = signal<string | null>(null);

  protected readonly unidad = signal<Unidad | null>(null);
  protected readonly enviando = signal(false);
  protected readonly mensaje = signal<string | null>(null);
  protected readonly errorForm = signal<string | null>(null);
  protected organismo: Organismo = 'ADUANAS';
  protected tipo: TipoInspeccion = 'AFORO';
  protected resultado: ResultadoInspeccion = 'CONFORME';
  protected documentoRef = '';
  protected observaciones = '';

  ngOnInit(): void {
    this.cargar();
  }

  protected esCoherente(): boolean {
    return coherente(this.tipo, this.resultado);
  }

  protected resultadoEsperado(): string {
    return resultadoSugerido(this.tipo) ?? '';
  }

  protected cambiarTipo(t: TipoInspeccion): void {
    this.tipo = t;
    const sugerido = resultadoSugerido(t);
    if (sugerido) this.resultado = sugerido;
  }

  protected buscarUnidad(codigo: string): void {
    this.mensaje.set(null);
    this.errorForm.set(null);
    this.inventario.porCodigo(codigo).subscribe({
      next: (u) => this.unidad.set(u),
      error: (e) => {
        this.unidad.set(null);
        this.errorForm.set(mensajeError(e));
      },
    });
  }

  protected registrar(u: Unidad): void {
    this.enviando.set(true);
    this.errorForm.set(null);
    this.api
      .registrar(u.id, {
        organismo: this.organismo,
        tipo: this.tipo,
        resultado: this.resultado,
        documentoRef: this.documentoRef.trim() || null,
        observaciones: this.observaciones.trim() || null,
      })
      .subscribe({
        next: () => {
          this.enviando.set(false);
          this.mensaje.set(`Inspección registrada para ${u.codigo}.`);
          this.limpiar(false);
          this.buscar();
        },
        error: (e) => {
          this.enviando.set(false);
          this.errorForm.set(mensajeError(e));
        },
      });
  }

  protected limpiar(borrarMensaje = true): void {
    this.unidad.set(null);
    this.documentoRef = '';
    this.observaciones = '';
    this.tipo = 'AFORO';
    this.resultado = 'CONFORME';
    this.errorForm.set(null);
    if (borrarMensaje) this.mensaje.set(null);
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
    this.api.listar(this.filtro(), this.pagina(), this.tamano).subscribe({
      next: (p) => {
        this.filas.set(p.content);
        this.total.set(p.totalElements);
        this.error.set(null);
      },
      error: (e) => this.error.set(mensajeError(e)),
    });
  }
}
