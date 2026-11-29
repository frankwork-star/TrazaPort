import { Component, OnInit, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatPaginatorModule, PageEvent } from '@angular/material/paginator';
import { MatSelectModule } from '@angular/material/select';
import { MatSnackBar } from '@angular/material/snack-bar';
import { MatTableModule } from '@angular/material/table';
import { RouterLink } from '@angular/router';
import { AuthStore } from '../../core/auth.store';
import { ContenedoresService, DocumentosService } from '../../core/documentos.service';
import { mensajeError } from '../../core/errores';
import { etiquetaEstado } from '../../core/etiquetas';
import { contenedorValidator, normalizarContenedor } from '../../core/iso6346';
import { Contenedor, Documento } from '../../core/models';

@Component({
  selector: 'app-contenedores',
  imports: [
    ReactiveFormsModule,
    RouterLink,
    MatTableModule,
    MatPaginatorModule,
    MatButtonModule,
    MatFormFieldModule,
    MatInputModule,
    MatSelectModule,
  ],
  template: `
    <section class="pagina">
      <header class="cabecera">
        <h1>Contenedores</h1>
        @if (puedeEscribir) {
          <button mat-flat-button type="button" (click)="abrirCrear()">Nuevo contenedor</button>
        }
      </header>

      <form class="filtros" (submit)="$event.preventDefault(); buscar()">
        <mat-form-field appearance="outline">
          <mat-label>Número</mat-label>
          <input matInput [value]="q()" (input)="q.set($any($event.target).value)" placeholder="CSQU" />
        </mat-form-field>
        <mat-form-field appearance="outline">
          <mat-label>Estado</mat-label>
          <mat-select [value]="estadoFiltro()" (selectionChange)="estadoFiltro.set($event.value)">
            <mat-option value="">Todos</mat-option>
            @for (e of estados; track e) {
              <mat-option [value]="e">{{ etiqueta(e) }}</mat-option>
            }
          </mat-select>
        </mat-form-field>
        <button mat-button type="submit">Buscar</button>
      </form>

      @if (formAbierto()) {
        <form class="formulario" [formGroup]="form" (ngSubmit)="guardar()">
          <h2>{{ editando() ? 'Editar contenedor' : 'Nuevo contenedor' }}</h2>
          <mat-form-field appearance="outline">
            <mat-label>Número (ISO 6346)</mat-label>
            <input matInput formControlName="numero" placeholder="CSQU3054383" maxlength="15" (blur)="formatear()" />
            @if (form.controls.numero.errors?.['contenedor']) {
              <mat-error>Número inválido: revisa las letras y el dígito verificador.</mat-error>
            }
          </mat-form-field>
          <mat-form-field appearance="outline">
            <mat-label>Tipo y tamaño (opcional)</mat-label>
            <input matInput formControlName="tipoTamano" placeholder="40HC" maxlength="4" />
            @if (form.controls.tipoTamano.errors?.['pattern']) {
              <mat-error>Formato 20DV, 40HC…</mat-error>
            }
          </mat-form-field>
          <mat-form-field appearance="outline">
            <mat-label>MASTER (o BL único)</mat-label>
            <mat-select formControlName="documentoId">
              @for (d of masters(); track d.id) {
                <mat-option [value]="d.id">{{ d.numero }} · {{ d.clienteNombre }}</mat-option>
              }
            </mat-select>
          </mat-form-field>
          <mat-form-field appearance="outline">
            <mat-label>Sello (opcional)</mat-label>
            <input matInput formControlName="sello" maxlength="30" />
          </mat-form-field>
          @if (error()) { <p class="error" role="alert">{{ error() }}</p> }
          <div class="acciones">
            <button mat-flat-button type="submit" [disabled]="form.invalid || guardando()">Guardar</button>
            <button mat-button type="button" (click)="cerrar()">Cancelar</button>
          </div>
        </form>
      }

      <table mat-table [dataSource]="contenedores()" class="tabla">
        <ng-container matColumnDef="numero">
          <th mat-header-cell *matHeaderCellDef>Número</th>
          <td mat-cell *matCellDef="let c">{{ c.numero }}</td>
        </ng-container>
        <ng-container matColumnDef="tipo">
          <th mat-header-cell *matHeaderCellDef>Tipo</th>
          <td mat-cell *matCellDef="let c">{{ c.tipoTamano ?? '—' }}</td>
        </ng-container>
        <ng-container matColumnDef="documento">
          <th mat-header-cell *matHeaderCellDef>MASTER</th>
          <td mat-cell *matCellDef="let c"><a [routerLink]="['/documentos', c.documentoId]">{{ c.documentoNumero }}</a></td>
        </ng-container>
        <ng-container matColumnDef="sello">
          <th mat-header-cell *matHeaderCellDef>Sello</th>
          <td mat-cell *matCellDef="let c">{{ c.sello ?? '—' }}</td>
        </ng-container>
        <ng-container matColumnDef="estado">
          <th mat-header-cell *matHeaderCellDef>Estado</th>
          <td mat-cell *matCellDef="let c">{{ etiqueta(c.estado) }}</td>
        </ng-container>
        <ng-container matColumnDef="acciones">
          <th mat-header-cell *matHeaderCellDef>Acciones</th>
          <td mat-cell *matCellDef="let c">
            @if (puedeEscribir) { <button mat-button type="button" (click)="abrirEditar(c)">Editar</button> }
          </td>
        </ng-container>
        <tr mat-header-row *matHeaderRowDef="columnas"></tr>
        <tr mat-row *matRowDef="let fila; columns: columnas"></tr>
      </table>
      @if (contenedores().length === 0) { <p class="nota">No hay contenedores que mostrar.</p> }
      <mat-paginator [length]="total()" [pageSize]="tamano" [pageIndex]="pagina()" [pageSizeOptions]="[10, 20, 50]" (page)="cambiarPagina($event)" />
    </section>
  `,
  styles: `
    .pagina { padding: 24px; }
    .cabecera { display: flex; justify-content: space-between; align-items: center; }
    .filtros { display: flex; gap: 12px; align-items: baseline; flex-wrap: wrap; }
    .formulario { display: grid; gap: 8px; max-width: 420px; margin: 16px 0 24px; }
    .acciones { display: flex; gap: 8px; }
    .error { color: #b3261e; margin: 0; }
    .nota { opacity: .75; }
    .tabla { width: 100%; }
    @media (max-width: 720px) { .pagina { padding: 12px; } .tabla { display: block; overflow-x: auto; } }
  `,
})
export class Contenedores implements OnInit {
  private readonly servicio = inject(ContenedoresService);
  private readonly documentosApi = inject(DocumentosService);
  private readonly aviso = inject(MatSnackBar);
  private readonly fb = inject(FormBuilder).nonNullable;
  protected readonly puedeEscribir = inject(AuthStore).tieneRol('ENCARGADO_DOCUMENTAL');

  protected readonly estados = ['ESPERADO', 'RECIBIDO', 'DESCONSOLIDADO', 'DESPACHADO'];
  protected readonly etiqueta = etiquetaEstado;
  protected readonly columnas = ['numero', 'tipo', 'documento', 'sello', 'estado', 'acciones'];

  protected readonly contenedores = signal<Contenedor[]>([]);
  protected readonly masters = signal<Documento[]>([]);
  protected readonly total = signal(0);
  protected readonly pagina = signal(0);
  protected tamano = 20;
  protected readonly q = signal('');
  protected readonly estadoFiltro = signal('');

  protected readonly formAbierto = signal(false);
  protected readonly editando = signal<Contenedor | null>(null);
  protected readonly guardando = signal(false);
  protected readonly error = signal<string | null>(null);

  protected readonly form = this.fb.group({
    numero: ['', [Validators.required, contenedorValidator()]],
    tipoTamano: ['', [Validators.pattern(/^[0-9]{2}[A-Za-z]{2}$/)]],
    documentoId: ['', [Validators.required]],
    sello: [''],
  });

  ngOnInit(): void {
    this.cargar();
    if (this.puedeEscribir) {
      this.documentosApi.listar('', 'MASTER', '', 0, 100).subscribe({
        next: (p) => this.masters.set(p.content),
        error: () => this.masters.set([]),
      });
    }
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

  protected abrirCrear(): void {
    this.editando.set(null);
    this.form.reset({ numero: '', tipoTamano: '', documentoId: '', sello: '' });
    this.error.set(null);
    this.formAbierto.set(true);
  }

  protected abrirEditar(c: Contenedor): void {
    this.editando.set(c);
    this.form.reset({ numero: c.numero, tipoTamano: c.tipoTamano ?? '', documentoId: c.documentoId, sello: c.sello ?? '' });
    this.error.set(null);
    this.formAbierto.set(true);
  }

  protected cerrar(): void {
    this.formAbierto.set(false);
    this.editando.set(null);
    this.error.set(null);
  }

  /** Al salir del campo deja el número normalizado (mayúsculas, sin espacios) si es válido. */
  protected formatear(): void {
    const n = normalizarContenedor(this.form.controls.numero.value);
    if (n) this.form.controls.numero.setValue(n);
  }

  protected guardar(): void {
    if (this.form.invalid || this.guardando()) return;
    const v = this.form.getRawValue();
    const cuerpo = {
      numero: v.numero.trim(),
      tipoTamano: v.tipoTamano.trim().toUpperCase() || null,
      documentoId: v.documentoId,
      sello: v.sello.trim() || null,
    };
    const actual = this.editando();
    this.guardando.set(true);
    this.error.set(null);
    (actual ? this.servicio.actualizar(actual.id, cuerpo) : this.servicio.crear(cuerpo)).subscribe({
      next: () => {
        this.guardando.set(false);
        this.cerrar();
        this.cargar();
        this.aviso.open('Contenedor guardado.', 'Cerrar', { duration: 3000 });
      },
      error: (e: unknown) => {
        this.guardando.set(false);
        this.error.set(mensajeError(e));
      },
    });
  }

  private cargar(): void {
    this.servicio.listar(this.q().trim(), this.estadoFiltro(), this.pagina(), this.tamano).subscribe({
      next: (p) => {
        this.contenedores.set(p.content);
        this.total.set(p.totalElements);
      },
      error: (e: unknown) => this.aviso.open(mensajeError(e), 'Cerrar', { duration: 6000 }),
    });
  }
}
