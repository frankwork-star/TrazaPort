import { Component, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { Router } from '@angular/router';
import { AuthStore } from '../../core/auth.store';
import { mensajeError } from '../../core/errores';

@Component({
  selector: 'app-login',
  imports: [ReactiveFormsModule, MatFormFieldModule, MatInputModule, MatButtonModule],
  template: `
    <div class="entrada">
      <aside class="marca" aria-hidden="true">
        <div class="logo">
          <svg viewBox="0 0 24 24" width="28" height="28" focusable="false">
            <rect width="24" height="24" rx="4" fill="#fff" />
            <path d="M5 5h2v14H5zM9 5h1v14H9zM12 5h3v14h-3zM17 5h1v14h-1zM19.5 5H21v14h-1.5z" fill="#000" />
          </svg>
          <span>TrazaPort</span>
        </div>
        <p class="lema">Cada unidad de carga, con su código y su historia.</p>
      </aside>

      <section class="formulario-acceso" aria-labelledby="titulo-acceso">
        <p class="logo logo-movil">
          <svg viewBox="0 0 24 24" width="28" height="28" aria-hidden="true" focusable="false">
            <rect width="24" height="24" rx="4" fill="#000" />
            <path d="M5 5h2v14H5zM9 5h1v14H9zM12 5h3v14h-3zM17 5h1v14h-1zM19.5 5H21v14h-1.5z" fill="#fff" />
          </svg>
          <span>TrazaPort</span>
        </p>
        <h1 id="titulo-acceso">Ingresar</h1>
        <form [formGroup]="form" (ngSubmit)="entrar()" novalidate>
          <mat-form-field appearance="outline" class="campo">
            <mat-label>Correo</mat-label>
            <input matInput type="email" formControlName="email" autocomplete="username" inputmode="email" />
            @if (form.controls.email.touched && form.controls.email.invalid) {
              <mat-error>Ingresa un correo válido.</mat-error>
            }
          </mat-form-field>
          <mat-form-field appearance="outline" class="campo">
            <mat-label>Contraseña</mat-label>
            <input matInput type="password" formControlName="password" autocomplete="current-password" />
            @if (form.controls.password.touched && form.controls.password.invalid) {
              <mat-error>Ingresa tu contraseña.</mat-error>
            }
          </mat-form-field>
          @if (error()) {
            <p class="error" role="alert">{{ error() }}</p>
          }
          <button mat-flat-button type="submit" class="enviar" [disabled]="form.invalid || cargando()">
            {{ cargando() ? 'Ingresando…' : 'Ingresar' }}
          </button>
        </form>
      </section>
    </div>
  `,
  styles: `
    :host { display: block; }
    .entrada { display: grid; grid-template-columns: minmax(0, 1fr); min-height: 100dvh; }
    .marca { display: none; }
    .formulario-acceso { display: flex; flex-direction: column; justify-content: center; box-sizing: border-box; width: 100%; max-width: 28rem; margin: 0 auto; padding: 32px 20px; }
    .logo { display: inline-flex; align-items: center; gap: 10px; margin: 0 0 32px; font-size: 1.25rem; font-stretch: 125%; font-weight: 800; letter-spacing: -.01em; }
    .formulario-acceso h1 { margin-bottom: 24px; }
    form { display: grid; gap: 4px; }
    .campo { width: 100%; }
    .enviar { box-sizing: border-box; width: 100%; margin-top: 8px; }

    @media (min-width: 900px) {
      .entrada { grid-template-columns: minmax(0, 1fr) minmax(0, 1fr); }
      .marca { display: flex; flex-direction: column; justify-content: space-between; padding: 40px; background: #000; color: #fff; }
      .marca .logo { margin: 0; font-size: 1.5rem; }
      .lema { max-width: 16ch; margin: 0; font-size: clamp(2rem, 3.2vw, 3rem); font-stretch: 112%; font-weight: 750; line-height: 1.1; letter-spacing: -.02em; }
      .logo-movil { display: none; }
      .formulario-acceso { padding: 40px; }
    }
  `,
})
export class Login {
  private readonly fb = inject(FormBuilder);
  private readonly auth = inject(AuthStore);
  private readonly router = inject(Router);

  protected readonly cargando = signal(false);
  protected readonly error = signal<string | null>(null);

  protected readonly form = this.fb.nonNullable.group({
    email: ['', [Validators.required, Validators.email]],
    password: ['', [Validators.required]],
  });

  protected entrar(): void {
    if (this.form.invalid || this.cargando()) return;
    this.cargando.set(true);
    this.error.set(null);
    const { email, password } = this.form.getRawValue();
    this.auth.login(email.trim(), password).subscribe({
      next: () => void this.router.navigate(['/']),
      error: (e: unknown) => {
        this.cargando.set(false);
        this.error.set(mensajeError(e));
        this.form.controls.password.reset('');
      },
    });
  }
}
