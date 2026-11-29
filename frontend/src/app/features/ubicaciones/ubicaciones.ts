import { Component, OnInit, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatPaginatorModule, PageEvent } from '@angular/material/paginator';
import { MatSelectModule } from '@angular/material/select';
import { MatSlideToggleModule } from '@angular/material/slide-toggle';
import { MatSnackBar } from '@angular/material/snack-bar';
import { MatTableModule } from '@angular/material/table';
import { Observable } from 'rxjs';
import { AuthStore } from '../../core/auth.store';
import { UbicacionesService } from '../../core/catalogos.service';
import { mensajeError } from '../../core/errores';
import { TIPOS_ZONA, TipoZona, Ubicacion } from '../../core/models';

type Panel = 'crear' | 'editar' | 'generar' | null;

const ZONA = Validators.pattern(/^[A-Za-z0-9]{1,6}$/);
const ENTERO = [Validators.required, Validators.min(1), Validators.max(99)];

@Component({
  selector: 'app-ubicaciones',
  imports: [
    ReactiveFormsModule,
    MatTableModule,
    MatPaginatorModule,
    MatButtonModule,
    MatFormFieldModule,
    MatInputModule,
    MatSelectModule,
    MatSlideToggleModule,
  ],
  template: `
    <section class="pagina">
      <header class="cabecera">
        <h1>Ubicaciones</h1>
        @if (puedeEditar) {
          <div class="acciones">
            <button mat-stroked-button type="button" (click)="abrirGenerar()">Generar por rango</button>
            <button mat-flat-button type="button" (click)="abrirCrear()">Nueva ubicación</button>
          </div>
        }
      </header>

      <form class="filtros" (submit)="$event.preventDefault(); buscar()">
        <mat-form-field appearance="outline">
          <mat-label>Código</mat-label>
          <input matInput [value]="q()" (input)="q.set($any($event.target).value)" placeholder="B-04" />
        </mat-form-field>
        <mat-form-field appearance="outline">
          <mat-label>Tipo de zona</mat-label>
          <mat-select [value]="tipoFiltro()" (selectionChange)="tipoFiltro.set($event.value)">
            <mat-option value="">Todas</mat-option>
            @for (t of tipos; track t) {
              <mat-option [value]="t">{{ t }}</mat-option>
            }
          </mat-select>
        </mat-form-field>
        <button mat-button type="submit">Buscar</button>
      </form>

      @if (panel() === 'crear' || panel() === 'editar') {
        <form class="formulario" [formGroup]="form" (ngSubmit)="guardar()">
          <h2>{{ panel() === 'editar' ? 'Editar ubicación' : 'Nueva ubicación' }}</h2>
          <mat-form-field appearance="outline">
            <mat-label>Tipo de zona</mat-label>
            <mat-select formControlName="tipoZona">
              @for (t of tipos; track t) {
                <mat-option [value]="t">{{ t }}</mat-option>
              }
            </mat-select>
          </mat-form-field>
          <mat-form-field appearance="outline">
            <mat-label>Zona</mat-label>
            <input matInput formControlName="zona" maxlength="6" />
            <mat-hint>1 a 6 letras o números. El código será ZONA-FILA-POSICIÓN-NIVEL.</mat-hint>
          </mat-form-field>
          <div class="fila">
            <mat-form-field appearance="outline"><mat-label>Fila</mat-label><input matInput type="number" formControlName="fila" /></mat-form-field>
            <mat-form-field appearance="outline"><mat-label>Posición</mat-label><input matInput type="number" formControlName="posicion" /></mat-form-field>
            <mat-form-field appearance="outline"><mat-label>Nivel</mat-label><input matInput type="number" formControlName="nivel" /></mat-form-field>
          </div>
          <mat-form-field appearance="outline">
            <mat-label>Capacidad (unidades)</mat-label>
            <input matInput type="number" formControlName="capacidad" />
          </mat-form-field>
          @if (error()) { <p class="error" role="alert">{{ error() }}</p> }
          <div class="acciones">
            <button mat-flat-button type="submit" [disabled]="form.invalid || guardando()">Guardar</button>
            <button mat-button type="button" (click)="cerrar()">Cancelar</button>
          </div>
        </form>
      }

      @if (panel() === 'generar') {
        <form class="formulario" [formGroup]="formGenerar" (ngSubmit)="generar()">
          <h2>Generar ubicaciones por rango</h2>
          <mat-form-field appearance="outline">
            <mat-label>Tipo de zona</mat-label>
            <mat-select formControlName="tipoZona">
              @for (t of tipos; track t) {
                <mat-option [value]="t">{{ t }}</mat-option>
              }
            </mat-select>
          </mat-form-field>
          <mat-form-field appearance="outline">
            <mat-label>Zona</mat-label>
            <input matInput formControlName="zona" maxlength="6" />
          </mat-form-field>
          <div class="fila">
            <mat-form-field appearance="outline"><mat-label>Fila desde</mat-label><input matInput type="number" formControlName="filaDesde" /></mat-form-field>
            <mat-form-field appearance="outline"><mat-label>Fila hasta</mat-label><input matInput type="number" formControlName="filaHasta" /></mat-form-field>
          </div>
          <div class="fila">
            <mat-form-field appearance="outline"><mat-label>Posición desde</mat-label><input matInput type="number" formControlName="posicionDesde" /></mat-form-field>
            <mat-form-field appearance="outline"><mat-label>Posición hasta</mat-label><input matInput type="number" formControlName="posicionHasta" /></mat-form-field>
          </div>
          <div class="fila">
            <mat-form-field appearance="outline"><mat-label>Nivel desde</mat-label><input matInput type="number" formControlName="nivelDesde" /></mat-form-field>
            <mat-form-field appearance="outline"><mat-label>Nivel hasta</mat-label><input matInput type="number" formControlName="nivelHasta" /></mat-form-field>
          </div>
          <mat-form-field appearance="outline">
            <mat-label>Capacidad por ubicación</mat-label>
            <input matInput type="number" formControlName="capacidad" />
            <mat-hint>Se crearán {{ totalAGenerar() }} ubicaciones (máximo 2000 por operación).</mat-hint>
          </mat-form-field>
          @if (error()) { <p class="error" role="alert">{{ error() }}</p> }
          <div class="acciones">
            <button mat-flat-button type="submit" [disabled]="formGenerar.invalid || guardando() || totalAGenerar() > 2000">Generar</button>
            <button mat-button type="button" (click)="cerrar()">Cancelar</button>
          </div>
        </form>
      }

      <table mat-table [dataSource]="ubicaciones()" class="tabla">
        <ng-container matColumnDef="codigo">
          <th mat-header-cell *matHeaderCellDef>Código</th>
          <td mat-cell *matCellDef="let u">{{ u.codigo }}</td>
        </ng-container>
        <ng-container matColumnDef="tipoZona">
          <th mat-header-cell *matHeaderCellDef>Zona</th>
          <td mat-cell *matCellDef="let u">{{ u.tipoZona }}</td>
        </ng-container>
        <ng-container matColumnDef="capacidad">
          <th mat-header-cell *matHeaderCellDef>Ocupación</th>
          <td mat-cell *matCellDef="let u">{{ u.ocupacion }} / {{ u.capacidad }}</td>
        </ng-container>
        <ng-container matColumnDef="activa">
          <th mat-header-cell *matHeaderCellDef>Activa</th>
          <td mat-cell *matCellDef="let u">
            <mat-slide-toggle
              [checked]="u.activa"
              [disabled]="!puedeEditar"
              (change)="cambiarActiva(u, $event.checked)"
              [attr.aria-label]="'Activar o desactivar ' + u.codigo"
            />
          </td>
        </ng-container>
        <ng-container matColumnDef="acciones">
          <th mat-header-cell *matHeaderCellDef>Acciones</th>
          <td mat-cell *matCellDef="let u">
            @if (puedeEditar) { <button mat-button type="button" (click)="abrirEditar(u)">Editar</button> }
          </td>
        </ng-container>
        <tr mat-header-row *matHeaderRowDef="columnas"></tr>
        <tr mat-row *matRowDef="let fila; columns: columnas"></tr>
      </table>
      @if (ubicaciones().length === 0) { <p class="vacio">No hay ubicaciones que mostrar.</p> }
      <mat-paginator [length]="total()" [pageSize]="tamano" [pageIndex]="pagina()" [pageSizeOptions]="[20, 50, 100]" (page)="cambiarPagina($event)" />
    </section>
  `,
  styles: `
    .pagina { padding: 24px; }
    .cabecera { display: flex; justify-content: space-between; align-items: center; flex-wrap: wrap; gap: 8px; }
    .filtros { display: flex; gap: 12px; align-items: baseline; flex-wrap: wrap; }
    .formulario { display: grid; gap: 8px; max-width: 460px; margin: 16px 0 24px; }
    .fila { display: grid; grid-template-columns: repeat(auto-fit, minmax(110px, 1fr)); gap: 8px; }
    .acciones { display: flex; gap: 8px; }
    .error { color: #b3261e; margin: 0; }
    .vacio { opacity: .7; padding: 12px 0; }
    .tabla { width: 100%; }
    @media (max-width: 720px) { .pagina { padding: 12px; } .tabla { display: block; overflow-x: auto; } }
  `,
})
export class Ubicaciones implements OnInit {
  private readonly servicio = inject(UbicacionesService);
  private readonly aviso = inject(MatSnackBar);
  private readonly fb = inject(FormBuilder);
  protected readonly puedeEditar = inject(AuthStore).tieneRol('ADMIN', 'JEFE_OPERACIONES');

  protected readonly tipos = TIPOS_ZONA;
  protected readonly columnas = ['codigo', 'tipoZona', 'capacidad', 'activa', 'acciones'];
  protected readonly ubicaciones = signal<Ubicacion[]>([]);
  protected readonly total = signal(0);
  protected readonly pagina = signal(0);
  protected tamano = 20;
  protected readonly q = signal('');
  protected readonly tipoFiltro = signal('');

  protected readonly panel = signal<Panel>(null);
  protected readonly editando = signal<Ubicacion | null>(null);
  protected readonly guardando = signal(false);
  protected readonly error = signal<string | null>(null);

  protected readonly form = this.fb.nonNullable.group({
    tipoZona: ['NORMAL' as TipoZona, [Validators.required]],
    zona: ['', [Validators.required, ZONA]],
    fila: [1, ENTERO],
    posicion: [1, ENTERO],
    nivel: [1, ENTERO],
    capacidad: [1, [Validators.required, Validators.min(1), Validators.max(32000)]],
  });

  protected readonly formGenerar = this.fb.nonNullable.group({
    tipoZona: ['NORMAL' as TipoZona, [Validators.required]],
    zona: ['', [Validators.required, ZONA]],
    filaDesde: [1, ENTERO],
    filaHasta: [1, ENTERO],
    posicionDesde: [1, ENTERO],
    posicionHasta: [1, ENTERO],
    nivelDesde: [1, ENTERO],
    nivelHasta: [1, ENTERO],
    capacidad: [1, [Validators.required, Validators.min(1), Validators.max(32000)]],
  });

  ngOnInit(): void {
    this.cargar();
  }

  protected totalAGenerar(): number {
    const v = this.formGenerar.getRawValue();
    const n = (a: number, b: number) => (a >= 1 && b >= a ? b - a + 1 : 0);
    return n(v.filaDesde, v.filaHasta) * n(v.posicionDesde, v.posicionHasta) * n(v.nivelDesde, v.nivelHasta);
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
    this.form.reset({ tipoZona: 'NORMAL', zona: '', fila: 1, posicion: 1, nivel: 1, capacidad: 1 });
    this.abrir('crear');
  }

  protected abrirEditar(u: Ubicacion): void {
    this.editando.set(u);
    this.form.reset({ tipoZona: u.tipoZona, zona: u.zona, fila: u.fila, posicion: u.posicion, nivel: u.nivel, capacidad: u.capacidad });
    this.abrir('editar');
  }

  protected abrirGenerar(): void {
    this.formGenerar.reset({
      tipoZona: 'NORMAL', zona: '', filaDesde: 1, filaHasta: 1, posicionDesde: 1, posicionHasta: 1,
      nivelDesde: 1, nivelHasta: 1, capacidad: 1,
    });
    this.abrir('generar');
  }

  protected cerrar(): void {
    this.panel.set(null);
    this.editando.set(null);
    this.error.set(null);
  }

  protected guardar(): void {
    if (this.form.invalid || this.guardando()) return;
    const actual = this.editando();
    const cuerpo = this.form.getRawValue();
    this.enviar(actual ? this.servicio.actualizar(actual.id, cuerpo) : this.servicio.crear(cuerpo), 'Ubicación guardada.');
  }

  protected generar(): void {
    if (this.formGenerar.invalid || this.guardando() || this.totalAGenerar() > 2000) return;
    const n = this.totalAGenerar();
    this.enviar(this.servicio.generar(this.formGenerar.getRawValue()), `Se crearon ${n} ubicaciones.`);
  }

  protected cambiarActiva(u: Ubicacion, activa: boolean): void {
    this.servicio.cambiarActiva(u.id, activa).subscribe({
      next: () => this.cargar(),
      error: (e: unknown) => {
        this.aviso.open(mensajeError(e), 'Cerrar', { duration: 6000 });
        this.cargar();
      },
    });
  }

  private abrir(p: Panel): void {
    this.error.set(null);
    this.panel.set(p);
  }

  private enviar(peticion: Observable<unknown>, mensaje: string): void {
    this.guardando.set(true);
    this.error.set(null);
    peticion.subscribe({
      next: () => {
        this.guardando.set(false);
        this.cerrar();
        this.cargar();
        this.aviso.open(mensaje, 'Cerrar', { duration: 4000 });
      },
      error: (e: unknown) => {
        this.guardando.set(false);
        this.error.set(mensajeError(e));
      },
    });
  }

  private cargar(): void {
    this.servicio.listar(this.q().trim(), this.tipoFiltro(), false, this.pagina(), this.tamano).subscribe({
      next: (p) => {
        this.ubicaciones.set(p.content);
        this.total.set(p.totalElements);
      },
      error: (e: unknown) => this.aviso.open(mensajeError(e), 'Cerrar', { duration: 6000 }),
    });
  }
}
