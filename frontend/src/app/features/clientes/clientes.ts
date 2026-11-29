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
import { AuthStore } from '../../core/auth.store';
import { ClientesService } from '../../core/catalogos.service';
import { mensajeError } from '../../core/errores';
import { Cliente, TIPOS_CLIENTE, TipoCliente } from '../../core/models';
import { normalizarRut, rutValidator } from '../../core/rut';

@Component({
  selector: 'app-clientes',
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
        <h1>Clientes</h1>
        @if (puedeEditar) {
          <button mat-flat-button type="button" (click)="abrirCrear()">Nuevo cliente</button>
        }
      </header>

      <form class="filtros" (submit)="$event.preventDefault(); buscar()">
        <mat-form-field appearance="outline">
          <mat-label>Buscar por RUT o razón social</mat-label>
          <input matInput [value]="q()" (input)="q.set($any($event.target).value)" />
        </mat-form-field>
        <button mat-button type="submit">Buscar</button>
      </form>

      @if (formAbierto()) {
        <form class="formulario" [formGroup]="form" (ngSubmit)="guardar()">
          <h2>{{ editando() ? 'Editar cliente' : 'Nuevo cliente' }}</h2>
          <mat-form-field appearance="outline">
            <mat-label>RUT</mat-label>
            <input matInput formControlName="rut" placeholder="12.345.678-5" (blur)="formatearRut()" />
            @if (form.controls.rut.errors?.['rut']) {
              <mat-error>El RUT no es válido: revisa el dígito verificador.</mat-error>
            }
          </mat-form-field>
          <mat-form-field appearance="outline">
            <mat-label>Razón social</mat-label>
            <input matInput formControlName="razonSocial" />
          </mat-form-field>
          <mat-form-field appearance="outline">
            <mat-label>Tipo</mat-label>
            <mat-select formControlName="tipo">
              @for (t of tipos; track t) {
                <mat-option [value]="t">{{ t }}</mat-option>
              }
            </mat-select>
          </mat-form-field>
          <mat-form-field appearance="outline">
            <mat-label>Correo de contacto (opcional)</mat-label>
            <input matInput type="email" formControlName="emailContacto" />
            @if (form.controls.emailContacto.errors?.['email']) {
              <mat-error>Ingresa un correo válido.</mat-error>
            }
          </mat-form-field>
          @if (error()) {
            <p class="error" role="alert">{{ error() }}</p>
          }
          <div class="acciones">
            <button mat-flat-button type="submit" [disabled]="form.invalid || guardando()">Guardar</button>
            <button mat-button type="button" (click)="cerrar()">Cancelar</button>
          </div>
        </form>
      }

      <table mat-table [dataSource]="clientes()" class="tabla">
        <ng-container matColumnDef="rut">
          <th mat-header-cell *matHeaderCellDef>RUT</th>
          <td mat-cell *matCellDef="let c">{{ c.rut }}</td>
        </ng-container>
        <ng-container matColumnDef="razonSocial">
          <th mat-header-cell *matHeaderCellDef>Razón social</th>
          <td mat-cell *matCellDef="let c">{{ c.razonSocial }}</td>
        </ng-container>
        <ng-container matColumnDef="tipo">
          <th mat-header-cell *matHeaderCellDef>Tipo</th>
          <td mat-cell *matCellDef="let c">{{ c.tipo }}</td>
        </ng-container>
        <ng-container matColumnDef="email">
          <th mat-header-cell *matHeaderCellDef>Correo</th>
          <td mat-cell *matCellDef="let c">{{ c.emailContacto ?? '—' }}</td>
        </ng-container>
        <ng-container matColumnDef="activo">
          <th mat-header-cell *matHeaderCellDef>Activo</th>
          <td mat-cell *matCellDef="let c">
            <mat-slide-toggle
              [checked]="c.activo"
              [disabled]="!puedeEditar"
              (change)="cambiarActivo(c, $event.checked)"
              [attr.aria-label]="'Activar o desactivar a ' + c.razonSocial"
            />
          </td>
        </ng-container>
        <ng-container matColumnDef="acciones">
          <th mat-header-cell *matHeaderCellDef>Acciones</th>
          <td mat-cell *matCellDef="let c">
            @if (puedeEditar) {
              <button mat-button type="button" (click)="abrirEditar(c)">Editar</button>
            }
          </td>
        </ng-container>
        <tr mat-header-row *matHeaderRowDef="columnas"></tr>
        <tr mat-row *matRowDef="let fila; columns: columnas"></tr>
      </table>
      @if (clientes().length === 0) {
        <p class="vacio">No hay clientes que mostrar.</p>
      }
      <mat-paginator
        [length]="total()"
        [pageSize]="tamano"
        [pageIndex]="pagina()"
        [pageSizeOptions]="[10, 20, 50]"
        (page)="cambiarPagina($event)"
      />
    </section>
  `,
  styles: `
    .pagina { padding: 24px; }
    .cabecera { display: flex; justify-content: space-between; align-items: center; }
    .filtros { display: flex; gap: 12px; align-items: baseline; flex-wrap: wrap; }
    .formulario { display: grid; gap: 8px; max-width: 420px; margin: 16px 0 24px; }
    .acciones { display: flex; gap: 8px; }
    .error { color: #b3261e; margin: 0; }
    .vacio { opacity: .7; padding: 12px 0; }
    .tabla { width: 100%; }
    @media (max-width: 720px) { .pagina { padding: 12px; } .tabla { display: block; overflow-x: auto; } }
  `,
})
export class Clientes implements OnInit {
  private readonly servicio = inject(ClientesService);
  private readonly aviso = inject(MatSnackBar);
  private readonly fb = inject(FormBuilder);
  protected readonly puedeEditar = inject(AuthStore).tieneRol('ADMIN', 'JEFE_OPERACIONES');

  protected readonly tipos = TIPOS_CLIENTE;
  protected readonly columnas = ['rut', 'razonSocial', 'tipo', 'email', 'activo', 'acciones'];
  protected readonly clientes = signal<Cliente[]>([]);
  protected readonly total = signal(0);
  protected readonly pagina = signal(0);
  protected tamano = 20;
  protected readonly q = signal('');

  protected readonly formAbierto = signal(false);
  protected readonly editando = signal<Cliente | null>(null);
  protected readonly guardando = signal(false);
  protected readonly error = signal<string | null>(null);

  protected readonly form = this.fb.nonNullable.group({
    rut: ['', [Validators.required, rutValidator()]],
    razonSocial: ['', [Validators.required, Validators.maxLength(150)]],
    tipo: ['IMPORTADOR' as TipoCliente, [Validators.required]],
    emailContacto: ['', [Validators.email, Validators.maxLength(120)]],
  });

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

  protected abrirCrear(): void {
    this.editando.set(null);
    this.form.reset({ rut: '', razonSocial: '', tipo: 'IMPORTADOR', emailContacto: '' });
    this.error.set(null);
    this.formAbierto.set(true);
  }

  protected abrirEditar(c: Cliente): void {
    this.editando.set(c);
    this.form.reset({ rut: c.rut, razonSocial: c.razonSocial, tipo: c.tipo, emailContacto: c.emailContacto ?? '' });
    this.error.set(null);
    this.formAbierto.set(true);
  }

  protected cerrar(): void {
    this.formAbierto.set(false);
    this.editando.set(null);
    this.error.set(null);
  }

  /** Al salir del campo, deja el RUT en formato normalizado si es válido. */
  protected formatearRut(): void {
    const normal = normalizarRut(this.form.controls.rut.value);
    if (normal) this.form.controls.rut.setValue(normal);
  }

  protected guardar(): void {
    if (this.form.invalid || this.guardando()) return;
    const v = this.form.getRawValue();
    const cuerpo = {
      rut: v.rut.trim(),
      razonSocial: v.razonSocial.trim(),
      tipo: v.tipo,
      emailContacto: v.emailContacto.trim() || null,
    };
    const actual = this.editando();
    this.guardando.set(true);
    this.error.set(null);
    (actual ? this.servicio.actualizar(actual.id, cuerpo) : this.servicio.crear(cuerpo)).subscribe({
      next: () => {
        this.guardando.set(false);
        this.cerrar();
        this.cargar();
        this.aviso.open('Cliente guardado.', 'Cerrar', { duration: 3000 });
      },
      error: (e: unknown) => {
        this.guardando.set(false);
        this.error.set(mensajeError(e));
      },
    });
  }

  protected cambiarActivo(c: Cliente, activo: boolean): void {
    this.servicio.cambiarActivo(c.id, activo).subscribe({
      next: () => this.cargar(),
      error: (e: unknown) => {
        this.aviso.open(mensajeError(e), 'Cerrar', { duration: 6000 });
        this.cargar();
      },
    });
  }

  private cargar(): void {
    this.servicio.listar(this.q().trim(), false, this.pagina(), this.tamano).subscribe({
      next: (p) => {
        this.clientes.set(p.content);
        this.total.set(p.totalElements);
      },
      error: (e: unknown) => this.aviso.open(mensajeError(e), 'Cerrar', { duration: 6000 }),
    });
  }
}
