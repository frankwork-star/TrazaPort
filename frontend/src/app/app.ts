import { Component, inject, signal } from '@angular/core';
import { HealthService } from './core/health.service';

@Component({
  selector: 'app-root',
  templateUrl: './app.html',
  styleUrl: './app.scss',
})
export class App {
  private readonly health = inject(HealthService);
  readonly estado = signal('consultando…');

  constructor() {
    this.health.estado().subscribe({
      next: (r) => this.estado.set(r.estado),
      error: () => this.estado.set('sin respuesta'),
    });
  }
}