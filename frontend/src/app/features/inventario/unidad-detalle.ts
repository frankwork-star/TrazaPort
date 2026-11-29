import { Component, OnInit, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { MatButtonModule } from '@angular/material/button';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { AuthStore } from '../../core/auth.store';
import { mensajeError } from '../../core/errores';
import { etiquetaEstado } from '../../core/etiquetas';
import { EventoUnidad, InventarioService, Unidad, textoAlerta } from '../../core/inventario.service';

@Component({
  selector: 'app-unidad-detalle',
  imports: [RouterLink, DatePipe, MatButtonModule],
  template: `
    <section class="pagina">
      <header class="cabecera">
        <a mat-button routerLink="/inventario">← Inventario</a>
        @if (puedeMover && u(); as x) {
          <a mat-flat-button routerLink="/movimientos" [queryParams]="{ codigo: x.codigo }">Mover</a>
        }
      </header>
      @if (error()) { <p class="error" role="alert">{{ error() }}</p> }

      @if (u(); as x) {
        <h1><span class="codigo">{{ x.codigo }}</span></h1>
        @if (alerta(x); as a) { <p class="insignia" [class.critica]="x.vencida || x.nivelAlerta >= 85">{{ a }}</p> }
        <dl class="datos">
          <dt>Descripción</dt><dd>{{ x.descripcion }} · {{ etiqueta(x.tipo) }} · {{ x.bultos }} bultos · {{ x.pesoKg }} kg</dd>
          <dt>Código externo</dt><dd>{{ x.codigoExterno ?? '—' }}</dd>
          <dt>Documento</dt><dd>{{ x.documentoNumero ?? 'Sin documento' }}</dd>
          <dt>Cliente</dt><dd>{{ x.clienteNombre ?? '—' }}</dd>
          <dt>Ubicación</dt><dd>{{ x.ubicacionCodigo ?? 'Sin ubicar' }}</dd>
          <dt>Estado</dt><dd>{{ etiqueta(x.estadoOperativo) }} · {{ etiqueta(x.estadoAduanero) }} · {{ etiqueta(x.estadoFisico) }}</dd>
          <dt>Recibida</dt><dd>{{ x.fechaRecepcion | date: 'dd-MM-yyyy' }} ({{ x.diasEnDeposito }} días en depósito)</dd>
          <dt>Límite de depósito</dt><dd>{{ x.fechaLimiteDeposito | date: 'dd-MM-yyyy' }}</dd>
        </dl>

        <h2>Historial</h2>
        <ol class="linea">
          @for (e of eventos(); track e.id) {
            <li>
              <strong>{{ etiqueta(e.tipoEvento) }}</strong>
              <span class="cuando">{{ e.fechaHoraEvento | date: 'dd-MM-yyyy HH:mm' }}@if (e.origen === 'DIFERIDO') { (diferido) }</span>
              <div>
                @if (e.ubicacionOrigen || e.ubicacionDestino) { {{ e.ubicacionOrigen ?? '—' }} → {{ e.ubicacionDestino ?? '—' }} · }
                {{ e.usuario ?? 'sistema' }}@if (e.equipo) { · equipo {{ e.equipo }} }
                @if (e.documentoRef) { · {{ e.documentoRef }} }
              </div>
              @if (e.observaciones) { <div class="nota">{{ e.observaciones }}</div> }
            </li>
          }
        </ol>
        @if (eventos().length === 0) { <p class="nota">Sin eventos.</p> }
      }
    </section>
  `,
  styles: `
    .pagina { padding: 24px; max-width: 900px; }
    .cabecera { display: flex; justify-content: space-between; align-items: center; }
    .codigo { font-family: ui-monospace, monospace; letter-spacing: .08em; }
    .datos { display: grid; grid-template-columns: max-content 1fr; gap: 4px 16px; }
    .datos dt { font-weight: 600; } .datos dd { margin: 0; }
    .insignia { display: inline-block; padding: 2px 10px; border-radius: 10px; border: 1px solid #8a5a00; color: #8a5a00; }
    .insignia.critica { border-color: #b3261e; color: #b3261e; font-weight: 600; }
    .linea { list-style: none; padding: 0; border-left: 2px solid #8886; margin-left: 6px; }
    .linea li { padding: 0 0 14px 14px; position: relative; }
    .linea li::before { content: ''; position: absolute; left: -7px; top: 6px; width: 10px; height: 10px; border-radius: 50%; background: currentColor; }
    .cuando { margin-left: 8px; opacity: .75; } .nota { opacity: .75; } .error { color: #b3261e; }
    @media (max-width: 720px) { .pagina { padding: 12px; } }
  `,
})
export class UnidadDetalleComponent implements OnInit {
  private readonly route = inject(ActivatedRoute);
  private readonly api = inject(InventarioService);
  protected readonly puedeMover = inject(AuthStore).tieneRol('OPERADOR');
  protected readonly etiqueta = etiquetaEstado;
  protected readonly alerta = textoAlerta;
  protected readonly u = signal<Unidad | null>(null);
  protected readonly eventos = signal<EventoUnidad[]>([]);
  protected readonly error = signal<string | null>(null);

  ngOnInit(): void {
    this.route.paramMap.subscribe((p) => {
      const id = p.get('id');
      if (!id) return;
      this.api.obtener(id).subscribe({ next: (x) => this.u.set(x), error: (e) => this.error.set(mensajeError(e)) });
      this.api.historial(id).subscribe({ next: (x) => this.eventos.set(x), error: (e) => this.error.set(mensajeError(e)) });
    });
  }
}
