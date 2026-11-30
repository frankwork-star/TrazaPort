import { Component, OnInit, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { Observable } from 'rxjs';
import { AuthStore } from '../../core/auth.store';
import { ACCION_MOTIVO, Despacho, DespachosService, TITULO_MOTIVO } from '../../core/despachos.service';
import { mensajeError } from '../../core/errores';
import { etiquetaEstado } from '../../core/etiquetas';
import { InputCodigo } from '../../shared/input-codigo';

@Component({
  selector: 'app-despacho-detalle',
  imports: [RouterLink, DatePipe, FormsModule, MatButtonModule, MatFormFieldModule, MatInputModule, InputCodigo],
  template: `
    <section class="pagina">
      <header class="cabecera">
        <a mat-button routerLink="/despachos">← Despachos</a>
      </header>
      @if (error()) { <p class="error" role="alert">{{ error() }}</p> }
      @if (aviso()) { <p class="exito" role="status">{{ aviso() }}</p> }

      @if (d(); as x) {
        <h1>Despacho {{ x.numero }} <span class="estado">{{ etiqueta(x.estado) }}</span></h1>
        <dl class="datos">
          <dt>Cliente</dt><dd>{{ x.clienteNombre }}</dd>
          <dt>Referencia</dt><dd>{{ x.documentoRef ?? '—' }}</dd>
          <dt>Solicitado</dt><dd>{{ x.creadoEn | date: 'dd-MM-yyyy HH:mm' }}</dd>
          @if (x.validadoEn) { <dt>Validado</dt><dd>{{ x.validadoEn | date: 'dd-MM-yyyy HH:mm' }}</dd> }
          @if (x.ejecutadoEn) {
            <dt>Ejecutado</dt><dd>{{ x.ejecutadoEn | date: 'dd-MM-yyyy HH:mm' }} · camión {{ x.patenteCamion }} · {{ x.nombreConductor }}</dd>
          }
        </dl>

        @if (x.estado === 'BLOQUEADO' && x.motivosBloqueo.length > 0) {
          <div class="bloqueo" role="alert">
            <h2>Despacho bloqueado: {{ x.motivosBloqueo.length }} motivo(s)</h2>
            <ul>
              @for (m of x.motivosBloqueo; track $index) {
                <li>
                  <strong>{{ titulo(m.codigo) }}</strong> — unidad <span class="codigo">{{ m.unidad }}</span>: {{ m.detalle }}
                  <div class="nota">Qué hacer: {{ accion(m.codigo) }}</div>
                </li>
              }
            </ul>
            @if (puedeValidar) { <p class="nota">Cuando corrijas la causa, pulsa “Validar” otra vez.</p> }
          </div>
        }

        <h2>Unidades</h2>
        <table class="plano">
          <thead><tr><th>Código</th><th>Descripción</th><th>A retirar</th><th>Disponibles</th><th>Estado</th><th>Ubicación</th></tr></thead>
          <tbody>
            @for (l of x.lineas; track l.unidadId) {
              <tr>
                <td class="codigo"><strong>{{ l.codigo }}</strong></td>
                <td>{{ l.descripcion }}</td>
                <td>{{ l.bultosRetirados }}</td>
                <td>{{ l.bultosDisponibles }}</td>
                <td>{{ etiqueta(l.estadoOperativo) }} · {{ etiqueta(l.estadoAduanero) }}</td>
                <td>{{ l.ubicacion ?? '—' }}</td>
              </tr>
            }
          </tbody>
        </table>

        <div class="acciones">
          @if (puedeValidar && (x.estado === 'SOLICITADO' || x.estado === 'BLOQUEADO')) {
            <button mat-flat-button type="button" (click)="ejecutarAccion(api.validar(x.id), 'Validación terminada.')" [disabled]="ocupado()">Validar</button>
          }
          @if (puedeValidar && x.estado !== 'EJECUTADO' && x.estado !== 'CANCELADO') {
            @if (confirmandoCancelar()) {
              <button mat-flat-button type="button" (click)="ejecutarAccion(api.cancelar(x.id), 'Despacho cancelado.')" [disabled]="ocupado()">Sí, cancelar despacho</button>
              <button mat-button type="button" (click)="confirmandoCancelar.set(false)">No</button>
            } @else {
              <button mat-stroked-button type="button" (click)="confirmandoCancelar.set(true)">Cancelar despacho</button>
            }
          }
        </div>

        @if (puedeEjecutar && x.estado === 'VALIDADO') {
          <form class="ejecucion" (submit)="$event.preventDefault(); ejecutar()">
            <h2>Ejecutar el despacho</h2>
            <p class="nota">Escanea (o digita) el código de cada unidad. Deben ser exactamente las {{ x.lineas.length }} del despacho.</p>
            <app-input-codigo #lector etiqueta="Escanear unidad" (enviado)="agregarCodigo($event)" />
            <ul class="codigos">
              @for (c of codigos(); track c) {
                <li>{{ c }} <button mat-button type="button" (click)="quitarCodigo(c)">Quitar</button></li>
              }
            </ul>
            <p><strong>{{ codigos().length }} de {{ x.lineas.length }}</strong> unidades escaneadas</p>
            <mat-form-field appearance="outline"><mat-label>Patente del camión</mat-label>
              <input matInput name="patente" maxlength="10" [ngModel]="patente()" (ngModelChange)="patente.set($event)" /></mat-form-field>
            <mat-form-field appearance="outline"><mat-label>Nombre del conductor</mat-label>
              <input matInput name="conductor" maxlength="100" [ngModel]="conductor()" (ngModelChange)="conductor.set($event)" /></mat-form-field>
            <mat-form-field appearance="outline"><mat-label>RUT del conductor (opcional)</mat-label>
              <input matInput name="rut" maxlength="12" [ngModel]="rut()" (ngModelChange)="rut.set($event)" /></mat-form-field>
            <button mat-flat-button type="submit" [disabled]="ocupado() || codigos().length === 0">Confirmar entrega</button>
          </form>
        }
      }
    </section>
  `,
  styles: `
    .pagina { padding: 24px; max-width: 960px; }
    .estado { font-size: .55em; padding: 2px 10px; border: 1px solid currentColor; border-radius: 10px; vertical-align: middle; }
    .datos { display: grid; grid-template-columns: max-content 1fr; gap: 4px 16px; }
    .datos dt { font-weight: 600; } .datos dd { margin: 0; }
    .plano { width: 100%; border-collapse: collapse; }
    .plano th, .plano td { border-bottom: 1px solid #8884; padding: 6px 8px; text-align: left; }
    .codigo { font-family: ui-monospace, monospace; letter-spacing: .05em; }
    .bloqueo { border: 2px solid #b3261e; border-radius: 8px; padding: 4px 16px; margin: 16px 0; }
    .acciones { display: flex; gap: 8px; margin: 16px 0; flex-wrap: wrap; }
    .ejecucion { display: grid; gap: 4px; max-width: 480px; margin-top: 16px; }
    .codigos { list-style: none; padding: 0; margin: 0; }
    .error { color: #b3261e; } .exito { color: #1b6e2f; font-weight: 600; } .nota { opacity: .75; }
    @media (max-width: 720px) { .pagina { padding: 12px; } .plano { display: block; overflow-x: auto; } }
  `,
})
export class DespachoDetalleComponent implements OnInit {
  private readonly route = inject(ActivatedRoute);
  protected readonly api = inject(DespachosService);
  private readonly auth = inject(AuthStore);
  protected readonly puedeValidar = this.auth.tieneRol('JEFE_OPERACIONES', 'ENCARGADO_DOCUMENTAL');
  protected readonly puedeEjecutar = this.auth.tieneRol('OPERADOR');
  protected readonly etiqueta = etiquetaEstado;
  protected readonly titulo = (c: string): string => TITULO_MOTIVO[c] ?? c;
  protected readonly accion = (c: string): string => ACCION_MOTIVO[c] ?? 'Revisa la unidad.';

  protected readonly d = signal<Despacho | null>(null);
  protected readonly error = signal<string | null>(null);
  protected readonly aviso = signal<string | null>(null);
  protected readonly ocupado = signal(false);
  protected readonly confirmandoCancelar = signal(false);
  protected readonly codigos = signal<string[]>([]);
  protected readonly patente = signal('');
  protected readonly conductor = signal('');
  protected readonly rut = signal('');

  ngOnInit(): void {
    this.route.paramMap.subscribe((p) => {
      const id = p.get('id');
      if (id) this.cargar(id);
    });
  }

  private cargar(id: string): void {
    this.api.obtener(id).subscribe({
      next: (x) => this.d.set(x),
      error: (e) => this.error.set(mensajeError(e)),
    });
  }

  protected ejecutarAccion(peticion: Observable<Despacho>, exito: string): void {
    this.ocupado.set(true);
    this.error.set(null);
    this.aviso.set(null);
    peticion.subscribe({
      next: (x) => {
        this.d.set(x);
        this.ocupado.set(false);
        this.confirmandoCancelar.set(false);
        this.aviso.set(x.estado === 'BLOQUEADO' ? 'El despacho quedó bloqueado: revisa los motivos.' : exito);
      },
      error: (e) => {
        this.ocupado.set(false);
        this.error.set(mensajeError(e));
      },
    });
  }

  protected agregarCodigo(codigo: string): void {
    if (!this.codigos().includes(codigo)) this.codigos.update((l) => [...l, codigo]);
  }

  protected quitarCodigo(codigo: string): void {
    this.codigos.update((l) => l.filter((c) => c !== codigo));
  }

  protected ejecutar(): void {
    const x = this.d();
    if (!x) return;
    if (!this.patente().trim() || !this.conductor().trim()) {
      this.error.set('Indica la patente y el nombre del conductor.');
      return;
    }
    this.ejecutarAccion(
      this.api.ejecutar(x.id, {
        patente: this.patente().trim(),
        conductor: this.conductor().trim(),
        rutConductor: this.rut().trim() || null,
        codigos: this.codigos(),
      }),
      'Despacho ejecutado: las unidades salieron.',
    );
  }
}
