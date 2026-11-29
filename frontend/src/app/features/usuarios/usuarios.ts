import { DatePipe } from '@angular/common';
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
import { mensajeError } from '../../core/errores';
import { ClientesService } from '../../core/catalogos.service';
import { Cliente, ROLES, Rol, Usuario } from '../../core/models';
import { UsuariosService } from '../../core/usuarios.service';

type Modo = { tipo: 'crear' } | { tipo: 'editar'; usuario: Usuario } | { tipo: 'password'; usuario: Usuario };

/** Misma regla que el backend (RN-23): 12 a 64 caracteres con al menos una letra y un dígito. */
const passwordValida = Validators.pattern(/^(?=.*[A-Za-z])(?=.*\d).{12,64}$/);

@Component({
  selector: 'app-usuarios',
  imports: [
    DatePipe,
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
        <h1>Usuarios</h1>
        <button mat-flat-button type="button" (click)="abrirCrear()">Nuevo usuario</button>
      </header>

      @if (modo(); as m) {
        <form class="formulario" [formGroup]="form" (ngSubmit)="guardar()">
          <h2>
            @switch (m.tipo) {
              @case ('crear') { Nuevo usuario }
              @case ('editar') { Editar {{ m.usuario.email }} }
              @case ('password') { Restablecer contraseña de {{ m.usuario.email }} }
            }
          </h2>

          @if (m.tipo === 'crear') {
            <mat-form-field appearance="outline">
              <mat-label>Correo</mat-label>
              <input matInput type="email" formControlName="email" />
            </mat-form-field>
          }
          @if (m.tipo !== 'password') {
            <mat-form-field appearance="outline">
              <mat-label>Nombre completo</mat-label>
              <input matInput formControlName="nombreCompleto" />
            </mat-form-field>
            <mat-form-field appearance="outline">
              <mat-label>Rol</mat-label>
              <mat-select formControlName="rol">
                @for (r of roles; track r) {
                  <mat-option [value]="r">{{ r }}</mat-option>
                }
              </mat-select>
            </mat-form-field>
            @if (form.controls.rol.value === 'CLIENTE') {
              <mat-form-field appearance="outline">
                <mat-label>Cliente</mat-label>
                <mat-select formControlName="clienteId">
                  @for (c of clientes(); track c.id) {
                    <mat-option [value]="c.id">{{ c.razonSocial }} ({{ c.rut }})</mat-option>
                  }
                </mat-select>
                <mat-hint>Obligatorio para el rol CLIENTE.</mat-hint>
              </mat-form-field>
            }
          }
          @if (m.tipo !== 'editar') {
            <mat-form-field appearance="outline">
              <mat-label>Contraseña</mat-label>
              <input matInput type="password" formControlName="password" autocomplete="new-password" />
              <mat-hint>12 a 64 caracteres, con letras y números.</mat-hint>
            </mat-form-field>
          }

          @if (error()) {
            <p class="error" role="alert">{{ error() }}</p>
          }
          <div class="acciones">
            <button mat-flat-button type="submit" [disabled]="form.invalid || guardando()">Guardar</button>
            <button mat-button type="button" (click)="cerrar()">Cancelar</button>
          </div>
        </form>
      }

      <table mat-table [dataSource]="usuarios()" class="tabla">
        <ng-container matColumnDef="email">
          <th mat-header-cell *matHeaderCellDef>Correo</th>
          <td mat-cell *matCellDef="let u">{{ u.email }}</td>
        </ng-container>
        <ng-container matColumnDef="nombre">
          <th mat-header-cell *matHeaderCellDef>Nombre</th>
          <td mat-cell *matCellDef="let u">{{ u.nombreCompleto }}</td>
        </ng-container>
        <ng-container matColumnDef="rol">
          <th mat-header-cell *matHeaderCellDef>Rol</th>
          <td mat-cell *matCellDef="let u">{{ u.rol }}</td>
        </ng-container>
        <ng-container matColumnDef="ultimoLogin">
          <th mat-header-cell *matHeaderCellDef>Último acceso</th>
          <td mat-cell *matCellDef="let u">{{ u.ultimoLogin ? (u.ultimoLogin | date: 'dd-MM-yyyy HH:mm') : '—' }}</td>
        </ng-container>
        <ng-container matColumnDef="activo">
          <th mat-header-cell *matHeaderCellDef>Activo</th>
          <td mat-cell *matCellDef="let u">
            <mat-slide-toggle
              [checked]="u.activo"
              [disabled]="u.id === auth.usuario()?.id"
              (change)="cambiarActivo(u, $event.checked)"
              [attr.aria-label]="'Activar o desactivar a ' + u.email"
            />
          </td>
        </ng-container>
        <ng-container matColumnDef="acciones">
          <th mat-header-cell *matHeaderCellDef>Acciones</th>
          <td mat-cell *matCellDef="let u">
            <button mat-button type="button" (click)="abrirEditar(u)">Editar</button>
            <button mat-button type="button" (click)="abrirPassword(u)">Contraseña</button>
          </td>
        </ng-container>
        <tr mat-header-row *matHeaderRowDef="columnas"></tr>
        <tr mat-row *matRowDef="let fila; columns: columnas"></tr>
      </table>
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
    .formulario { display: grid; gap: 8px; max-width: 420px; margin: 16px 0 24px; }
    .acciones { display: flex; gap: 8px; }
    .error { color: #b3261e; margin: 0; }
    .tabla { width: 100%; }
    @media (max-width: 720px) { .pagina { padding: 12px; } .tabla { display: block; overflow-x: auto; } }
  `,
})
export class Usuarios implements OnInit {
  protected readonly auth = inject(AuthStore);
  private readonly servicio = inject(UsuariosService);
  private readonly aviso = inject(MatSnackBar);
  private readonly fb = inject(FormBuilder);
  private readonly clientesApi = inject(ClientesService);
  protected readonly clientes = signal<Cliente[]>([]);

  protected readonly roles = ROLES;
  protected readonly columnas = ['email', 'nombre', 'rol', 'ultimoLogin', 'activo', 'acciones'];
  protected readonly usuarios = signal<Usuario[]>([]);
  protected readonly total = signal(0);
  protected readonly pagina = signal(0);
  protected tamano = 20;

  protected readonly modo = signal<Modo | null>(null);
  protected readonly guardando = signal(false);
  protected readonly error = signal<string | null>(null);

  protected readonly form = this.fb.nonNullable.group({
    email: ['', [Validators.required, Validators.email]],
    nombreCompleto: ['', [Validators.required, Validators.maxLength(120)]],
    rol: ['OPERADOR' as Rol, [Validators.required]],
    clienteId: [''],
    password: ['', [Validators.required, passwordValida]],
  });

  ngOnInit(): void {
    this.cargar();
    // Solo clientes activos para asociar a un usuario con rol CLIENTE.
    this.clientesApi.listar('', true, 0, 100).subscribe({
      next: (p) => this.clientes.set(p.content),
      error: () => this.clientes.set([]),
    });
  }

  protected cargar(): void {
    this.servicio.listar(this.pagina(), this.tamano).subscribe({
      next: (p) => {
        this.usuarios.set(p.content);
        this.total.set(p.totalElements);
      },
      error: (e: unknown) => this.aviso.open(mensajeError(e), 'Cerrar', { duration: 6000 }),
    });
  }

  protected cambiarPagina(e: PageEvent): void {
    this.pagina.set(e.pageIndex);
    this.tamano = e.pageSize;
    this.cargar();
  }

  protected abrirCrear(): void {
    this.form.reset({ email: '', nombreCompleto: '', rol: 'OPERADOR', clienteId: '', password: '' });
    this.activar({ tipo: 'crear' }, ['email', 'nombreCompleto', 'rol', 'password']);
  }

  protected abrirEditar(u: Usuario): void {
    this.form.reset({ email: u.email, nombreCompleto: u.nombreCompleto, rol: u.rol, clienteId: u.clienteId ?? '', password: '' });
    this.activar({ tipo: 'editar', usuario: u }, ['nombreCompleto', 'rol']);
  }

  protected abrirPassword(u: Usuario): void {
    this.form.reset({ email: u.email, nombreCompleto: u.nombreCompleto, rol: u.rol, clienteId: '', password: '' });
    this.activar({ tipo: 'password', usuario: u }, ['password']);
  }

  protected cerrar(): void {
    this.modo.set(null);
    this.error.set(null);
    this.form.reset();
  }

  protected guardar(): void {
    const m = this.modo();
    if (!m || this.form.invalid || this.guardando()) return;
    const v = this.form.getRawValue();
    const clienteId = v.rol === 'CLIENTE' && v.clienteId.trim() ? v.clienteId.trim() : null;

    const peticion: Observable<unknown> =
      m.tipo === 'crear'
        ? this.servicio.crear({ email: v.email.trim(), nombreCompleto: v.nombreCompleto.trim(), rol: v.rol, clienteId, password: v.password })
        : m.tipo === 'editar'
          ? this.servicio.actualizar(m.usuario.id, { nombreCompleto: v.nombreCompleto.trim(), rol: v.rol, clienteId })
          : this.servicio.restablecerPassword(m.usuario.id, v.password);

    this.guardando.set(true);
    this.error.set(null);
    peticion.subscribe({
      next: () => {
        this.guardando.set(false);
        this.cerrar();
        this.cargar();
        this.aviso.open('Cambios guardados.', 'Cerrar', { duration: 3000 });
      },
      error: (e: unknown) => {
        this.guardando.set(false);
        this.error.set(mensajeError(e));
      },
    });
  }

  protected cambiarActivo(u: Usuario, activo: boolean): void {
    this.servicio.cambiarActivo(u.id, activo).subscribe({
      next: () => this.cargar(),
      error: (e: unknown) => {
        this.aviso.open(mensajeError(e), 'Cerrar', { duration: 6000 });
        this.cargar(); // vuelve el interruptor al estado real
      },
    });
  }

  /** Solo los campos del modo actual son obligatorios: el resto se desactiva para no bloquear el envío. */
  private activar(modo: Modo, obligatorios: string[]): void {
    this.error.set(null);
    for (const [nombre, control] of Object.entries(this.form.controls)) {
      if (obligatorios.includes(nombre)) control.enable();
      else control.disable();
    }
    this.modo.set(modo);
  }
}
