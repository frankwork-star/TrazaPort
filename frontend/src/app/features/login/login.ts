import { Component, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { Router } from '@angular/router';
import { AuthStore } from '../../core/auth.store';
import { mensajeError } from '../../core/errores';

@Component({
  selector: 'app-login',
  imports: [ReactiveFormsModule, MatCardModule, MatFormFieldModule, MatInputModule, MatButtonModule],
  template: `
    <main class="contenedor">
      <mat-card class="tarjeta">
        <mat-card-header>
          <mat-card-title>TrazaPort</mat-card-title>
          <mat-card-subtitle>Ingreso al sistema</mat-card-subtitle>
        </mat-card-header>
        <form [formGroup]="form" (ngSubmit)="entrar()">
          <mat-card-content>
            <mat-form-field appearance="outline" class="campo">
              <mat-label>Correo</mat-label>
              <input matInput type="email" formControlName="email" autocomplete="username" />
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
          </mat-card-content>
          <mat-card-actions>
            <button mat-flat-button type="submit" [disabled]="form.invalid || cargando()">
              {{ cargando() ? 'Ingresando…' : 'Ingresar' }}
            </button>
          </mat-card-actions>
        </form>
      </mat-card>
    </main>
  `,
  styles: `
    .contenedor { display: grid; place-items: center; min-height: 100dvh; padding: 16px; }
    .tarjeta { width: 100%; max-width: 380px; padding: 8px; }
    .campo { width: 100%; margin-top: 12px; }
    .error { color: #b3261e; margin: 0 0 8px; }
    mat-card-actions { padding: 0 16px 16px; }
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
