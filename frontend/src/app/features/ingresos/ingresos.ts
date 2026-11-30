import { Component, OnInit, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { RouterLink } from '@angular/router';
import { AuthStore } from '../../core/auth.store';
import { mensajeError } from '../../core/errores';
import { etiquetaEstado } from '../../core/etiquetas';
import {
  IngresoEsperado, IngresosService, LARGO_MAXIMO_BUSQUEDA, textoEstadoIngreso,
} from '../../core/ingresos.service';

@Component({
  selector: 'app-ingresos',
  imports: [FormsModule, DatePipe, RouterLink, MatButtonModule, MatFormFieldModule, MatInputModule],
  template: `
    <section class="pagina">
      <h1>Ingresos esperados</h1>
      <p class="nota">
        Sin texto se muestra lo que se espera desde hace 3 días hasta dentro de 7 y aún no llega. Para buscar un
        camión que llega, escribe el número de BL (master o house), el número de contenedor o la patente.
      </p>

      <form class="busqueda" (submit)="$event.preventDefault(); buscar()">
        <mat-form-field appearance="outline" class="campo">
          <mat-label>BL, contenedor o patente</mat-label>
          <input matInput [(ngModel)]="texto" name="texto" [attr.maxlength]="maximo" autocomplete="off" />
        </mat-form-field>
        <div class="acciones">
          <button mat-flat-button type="submit" [disabled]="cargando()">Buscar</button>
          @if (texto) { <button mat-button type="button" (click)="limpiar()">Ver esperados</button> }
        </div>
      </form>

      @if (error()) { <p class="error" role="alert">{{ error() }}</p> }

      @for (i of filas(); track i.documentoId) {
        <article class="ingreso" [class.recibido]="i.estadoIngreso === 'RECIBIDO'" [class.atrasado]="i.estadoIngreso === 'ATRASADO'">
          <header>
            <strong><a [routerLink]="['/documentos', i.documentoId]">{{ i.numero }}</a></strong>
            <span class="estado">{{ textoEstado(i.estadoIngreso) }}</span>
            <span class="meta">{{ etiquetaOperacion(i.tipoOperacion) }}</span>
          </header>
          <p>
            Cliente: <strong>{{ i.cliente }}</strong>
            · Arribo estimado: <strong>{{ i.fechaArriboEstimada ? (i.fechaArriboEstimada | date: 'dd-MM-yyyy') : 'sin fecha' }}</strong>
          </p>
          <p class="meta">
            @if (i.contenedores) { Contenedores: {{ i.contenedores }} · }
            @if (i.naviera) { {{ i.naviera }} {{ i.naveViaje }} · }
            Aduana: {{ etiquetaEstado(i.estadoAduanero) }}
            @if (i.ultimaPatente) { · Última patente: {{ i.ultimaPatente }} }
          </p>
          @if (puedeRecepcionar && i.estadoIngreso !== 'RECIBIDO') {
            <a mat-stroked-button routerLink="/recepciones/nueva">Ir a recepción</a>
          }
        </article>
      }
      @if (buscado() && filas().length === 0) { <p class="nota">No se encontró ningún ingreso esperado.</p> }
    </section>
  `,
  styles: `
    .pagina { padding: 24px; } .busqueda { display: flex; flex-wrap: wrap; gap: 12px; align-items: flex-start; }
    .campo { min-width: 280px; } .acciones { display: flex; gap: 8px; align-items: center; height: 56px; }
    .ingreso { border: 1px solid #c8c8c8; border-radius: 8px; padding: 16px; margin-bottom: 16px; }
    .ingreso.recibido { opacity: .75; } .ingreso.atrasado { border-color: #b26a00; }
    .ingreso header { display: flex; gap: 12px; align-items: baseline; flex-wrap: wrap; }
    .estado { border: 1px solid currentColor; border-radius: 12px; padding: 0 8px; font-size: .85em; }
    .meta { opacity: .75; font-size: .9em; } .nota { opacity: .75; } .error { color: #b3261e; }
    @media (max-width: 720px) { .pagina { padding: 12px; } .campo { min-width: 0; width: 100%; } }
  `,
})
export class Ingresos implements OnInit {
  private readonly api = inject(IngresosService);
  protected readonly puedeRecepcionar = inject(AuthStore).tieneRol('OPERADOR');
  protected readonly maximo = LARGO_MAXIMO_BUSQUEDA;
  protected readonly textoEstado = textoEstadoIngreso;
  protected readonly etiquetaEstado = etiquetaEstado;
  protected texto = '';
  protected readonly filas = signal<IngresoEsperado[]>([]);
  protected readonly cargando = signal(false);
  protected readonly buscado = signal(false);
  protected readonly error = signal<string | null>(null);

  ngOnInit(): void {
    this.buscar();
  }

  protected etiquetaOperacion(t: string): string {
    return t === 'IMPORTACION' ? 'Importación' : t === 'EXPORTACION' ? 'Exportación' : t;
  }

  protected limpiar(): void {
    this.texto = '';
    this.buscar();
  }

  protected buscar(): void {
    this.cargando.set(true);
    this.error.set(null);
    this.api.buscar(this.texto).subscribe({
      next: (f) => {
        this.cargando.set(false);
        this.buscado.set(true);
        this.filas.set(f);
      },
      error: (e) => {
        this.cargando.set(false);
        this.error.set(mensajeError(e));
      },
    });
  }
}
