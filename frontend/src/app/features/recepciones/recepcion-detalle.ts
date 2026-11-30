import { Component, OnInit, ViewEncapsulation, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { AuthStore } from '../../core/auth.store';
import { DocumentosService } from '../../core/documentos.service';
import { mensajeError } from '../../core/errores';
import { etiquetaEstado } from '../../core/etiquetas';
import { Documento } from '../../core/models';
import { RecepcionDetalle, RecepcionesService } from '../../core/recepciones.service';

/** Comprobante de recepción imprimible (Ctrl+P / botón Imprimir) y etiquetas de las unidades. */
@Component({
  selector: 'app-recepcion-detalle',
  imports: [RouterLink, DatePipe, MatButtonModule, MatFormFieldModule, MatInputModule],
  encapsulation: ViewEncapsulation.None,
  template: `
    <section class="pagina recepcion">
      <header class="cabecera no-imprimir">
        <a mat-button routerLink="/recepciones">← Recepciones</a>
        @if (r(); as x) {
  <a mat-stroked-button [routerLink]="['/recepciones', x.id, 'comprobante']">Versiones y reemplazo</a>
}S
        <button mat-flat-button type="button" (click)="imprimir()">Imprimir comprobante</button>
      </header>
      @if (error()) { <p class="error" role="alert">{{ error() }}</p> }

      @if (r(); as x) {
        <article class="comprobante">
          <h1>Comprobante de recepción {{ x.comprobante?.numero }}</h1>
          <dl class="datos">
            <dt>Fecha y hora</dt><dd>{{ x.fechaHoraEvento | date: 'dd-MM-yyyy HH:mm' }} ({{ etiqueta(x.origen) }})</dd>
            <dt>Documento</dt><dd>{{ x.documentoNumero }}</dd>
            <dt>Contenedor</dt><dd>{{ x.contenedorNumero ?? '—' }}</dd>
            <dt>Camión</dt><dd>{{ x.patenteCamion }} · {{ x.nombreConductor }}{{ x.rutConductor ? ' (' + x.rutConductor + ')' : '' }}</dd>
            <dt>Sello recibido</dt><dd>{{ x.selloRecibido ?? '—' }}</dd>
            <dt>Recibido</dt><dd>{{ x.bultosRecibidos }} bultos · {{ x.pesoRecibidoKg }} kg · peso {{ etiqueta(x.tipoPeso).toLowerCase() }}</dd>
            <dt>Autorización aduana</dt><dd>{{ x.comprobante?.refAutorizacionAduana ?? 'Pendiente' }}</dd>
            <dt>Estado</dt><dd>{{ etiqueta(x.estado) }}</dd>
            @if (x.observaciones) { <dt>Observaciones</dt><dd>{{ x.observaciones }}</dd> }
          </dl>

          <h2>Unidades</h2>
          <table class="plano">
            <thead><tr><th>Código</th><th>Tipo</th><th>Descripción</th><th>Bultos</th><th>Peso (kg)</th><th>Físico</th><th>Aduanero</th><th>Límite depósito</th><th class="no-imprimir"></th></tr></thead>
            <tbody>
              @for (u of x.unidades; track u.id) {
                <tr>
                  <td><strong class="codigo">{{ u.codigo }}</strong></td>
                  <td>{{ etiqueta(u.tipo) }}</td>
                  <td>{{ u.descripcion }}</td>
                  <td>{{ u.bultos }}</td>
                  <td>{{ u.pesoKg }}</td>
                  <td>{{ etiqueta(u.estadoFisico) }}</td>
                  <td>{{ etiqueta(u.estadoAduanero) }}</td>
                  <td>{{ u.fechaLimiteDeposito | date: 'dd-MM-yyyy' }}</td>
                  <td class="no-imprimir">
                    @if (u.estadoAduanero === 'SOBRANTE_SIN_DOCUMENTO' && puedeAclarar) {
                      <button mat-button type="button" (click)="abrirAclarar(u.id)">Aclarar</button>
                    }
                  </td>
                </tr>
              }
            </tbody>
          </table>

          @if (x.incidencias.length > 0) {
            <h2>Incidencias</h2>
            <ul>
              @for (i of x.incidencias; track i.id) {
                <li><strong>{{ etiqueta(i.tipo) }}</strong>
                  @if (i.bultosDiferencia !== null) { · {{ i.bultosDiferencia }} bultos }
                  @if (i.kilosDiferencia !== null) { · {{ i.kilosDiferencia }} kg }
                  — {{ i.descripcion }} ({{ i.estado }})</li>
              }
            </ul>
          }
        </article>

        @if (aclarando()) {
          <form class="aclarar no-imprimir" (submit)="$event.preventDefault(); aclarar()">
            <h2>Asociar sobrante a un documento</h2>
            <p class="nota">Solo se acepta un documento aún pendiente de destinación.</p>
            <mat-form-field appearance="outline">
              <mat-label>Buscar documento</mat-label>
              <input matInput [value]="q()" (input)="q.set($any($event.target).value)" />
            </mat-form-field>
            <button mat-button type="button" (click)="buscarDocs()">Buscar</button>
            @for (d of docs(); track d.id) {
              <button type="button" class="opcion" [class.sel]="docElegido() === d.id" (click)="docElegido.set(d.id)">
                {{ d.numero }} · {{ d.clienteNombre }} · {{ etiqueta(d.estadoAduanero) }}
              </button>
            }
            <div class="acciones">
              <button mat-flat-button type="submit" [disabled]="!docElegido()">Asociar</button>
              <button mat-button type="button" (click)="aclarando.set(null)">Cancelar</button>
            </div>
          </form>
        }
      }
    </section>
  `,
  styles: `
    .recepcion { padding: 24px; max-width: 1100px; }
    .recepcion .cabecera { display: flex; justify-content: space-between; align-items: center; margin-bottom: 8px; }
    .recepcion .datos { display: grid; grid-template-columns: max-content 1fr; gap: 4px 16px; }
    .recepcion dt { font-weight: 600; } .recepcion dd { margin: 0; }
    .recepcion .plano { width: 100%; border-collapse: collapse; }
    .recepcion .plano th, .recepcion .plano td { border-bottom: 1px solid #8884; padding: 6px 8px; text-align: left; }
    .recepcion .codigo { font-family: ui-monospace, monospace; font-size: 1.15em; letter-spacing: .06em; }
    .recepcion .opcion { display: block; width: 100%; text-align: left; padding: 8px 12px; margin: 4px 0; border: 1px solid #8884; border-radius: 8px; background: transparent; color: inherit; cursor: pointer; }
    .recepcion .opcion.sel { border: 2px solid currentColor; }
    .recepcion .error { color: #b3261e; } .recepcion .nota { opacity: .75; }
    .recepcion .acciones { display: flex; gap: 8px; }
    @media (max-width: 720px) { .recepcion { padding: 12px; } .recepcion .plano { display: block; overflow-x: auto; } }
    @media print {
      mat-toolbar, nav, .no-imprimir { display: none !important; }
      .recepcion { padding: 0; max-width: none; }
      body { background: #fff !important; color: #000 !important; }
    }
  `,
})
export class RecepcionDetalleComponent implements OnInit {
  private readonly route = inject(ActivatedRoute);
  private readonly api = inject(RecepcionesService);
  private readonly docsApi = inject(DocumentosService);
  protected readonly puedeAclarar = inject(AuthStore).tieneRol('ENCARGADO_DOCUMENTAL');
  protected readonly etiqueta = etiquetaEstado;

  protected readonly r = signal<RecepcionDetalle | null>(null);
  protected readonly error = signal<string | null>(null);
  protected readonly aclarando = signal<string | null>(null);
  protected readonly q = signal('');
  protected readonly docs = signal<Documento[]>([]);
  protected readonly docElegido = signal('');

  ngOnInit(): void {
    this.route.paramMap.subscribe((p) => {
      const id = p.get('id');
      if (id) {
        this.api.obtener(id).subscribe({
          next: (d) => this.r.set(d),
          error: (e) => this.error.set(mensajeError(e)),
        });
      }
    });
  }

  protected imprimir(): void {
    window.print();
  }

  protected abrirAclarar(unidadId: string): void {
    this.aclarando.set(unidadId);
    this.docElegido.set('');
    this.docs.set([]);
  }

  protected buscarDocs(): void {
    this.docsApi.listar(this.q(), '', 'PENDIENTE_DESTINACION', 0, 10).subscribe({
      next: (p) => this.docs.set(p.content),
      error: (e) => this.error.set(mensajeError(e)),
    });
  }

  protected aclarar(): void {
    const r = this.r();
    const unidad = this.aclarando();
    if (!r || !unidad || !this.docElegido()) {
      return;
    }
    this.api.aclararSobrante(r.id, unidad, this.docElegido()).subscribe({
      next: (d) => {
        this.r.set(d);
        this.aclarando.set(null);
        this.error.set(null);
      },
      error: (e) => this.error.set(mensajeError(e)),
    });
  }
}
