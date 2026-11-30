import { Component, OnInit, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { AuthStore } from '../../core/auth.store';
import {
  ComprobanteVersion, ComprobantesService, MAX_MOTIVO, MAX_REFERENCIA, reemplazoValido, vigente,
} from '../../core/comprobantes.service';
import { mensajeError } from '../../core/errores';
import { etiquetaEstado } from '../../core/etiquetas';

@Component({
  selector: 'app-comprobante-versiones',
  imports: [RouterLink, DatePipe, FormsModule, MatButtonModule, MatFormFieldModule, MatInputModule, MatSelectModule],
  template: `
    <section class="pagina">
      <a mat-button [routerLink]="['/recepciones', recepcionId]">← Recepción</a>
      <h1>Comprobante {{ versiones()[0]?.numero }}</h1>
      <p class="nota">
        Un comprobante no se edita: se reemplaza. El reemplazo exige la referencia de autorización de Aduanas y el
        motivo, conserva el número y la fecha de emisión, sube la versión y deja anulada la anterior.
      </p>
      @if (error()) { <p class="error" role="alert">{{ error() }}</p> }
      @if (mensaje()) { <p class="ok" role="status">{{ mensaje() }}</p> }

      @if (actual(); as a) {
        @if (puedeReemplazar) {
          @if (!formAbierto()) {
            <button mat-flat-button type="button" (click)="abrir(a)">Reemplazar comprobante</button>
          } @else {
            <form class="form tarjeta" (submit)="$event.preventDefault(); enviar(a)">
              <h2>Reemplazo de la versión {{ a.version }}</h2>
              <mat-form-field appearance="outline">
                <mat-label>Referencia de autorización de Aduanas</mat-label>
                <input matInput [(ngModel)]="ref" name="ref" [attr.maxlength]="maxRef" />
              </mat-form-field>
              <mat-form-field appearance="outline">
                <mat-label>Tipo de peso</mat-label>
                <mat-select [(ngModel)]="tipoPeso" name="tipoPeso">
                  <mat-option value="DOCUMENTAL">{{ etiqueta('DOCUMENTAL') }}</mat-option>
                  <mat-option value="VERIFICADO">{{ etiqueta('VERIFICADO') }}</mat-option>
                </mat-select>
              </mat-form-field>
              <mat-form-field appearance="outline">
                <mat-label>Peso (kg)</mat-label>
                <input matInput type="number" min="0" step="0.01" [(ngModel)]="pesoKg" name="pesoKg" />
              </mat-form-field>
              <mat-form-field appearance="outline">
                <mat-label>Bultos</mat-label>
                <input matInput type="number" min="0" step="1" [(ngModel)]="bultos" name="bultos" />
              </mat-form-field>
              <mat-form-field appearance="outline" class="ancho">
                <mat-label>Motivo del reemplazo</mat-label>
                <textarea matInput rows="2" [attr.maxlength]="maxMotivo" [(ngModel)]="motivo" name="motivo"></textarea>
              </mat-form-field>
              @if (!valido(a)) {
                <p class="nota ancho">Completa la referencia y el motivo, y cambia al menos el tipo de peso, el peso o los bultos.</p>
              }
              <div class="acciones ancho">
                <button mat-flat-button type="submit" [disabled]="enviando() || !valido(a)">Emitir nueva versión</button>
                <button mat-button type="button" (click)="formAbierto.set(false)">Cancelar</button>
              </div>
            </form>
          }
        }
      }

      <h2>Versiones</h2>
      @for (v of versiones(); track v.id) {
        <article class="version" [class.anulada]="v.anulado">
          <header>
            <strong>Versión {{ v.version }}</strong>
            <span class="estado">{{ v.anulado ? 'Anulada' : 'Vigente' }}</span>
            <span class="meta">Emitido {{ v.fechaEmision | date: 'dd-MM-yyyy HH:mm' }}</span>
          </header>
          <p>{{ etiqueta(v.tipoPeso) }} · {{ v.pesoKg }} kg · {{ v.bultos }} bultos</p>
          @if (v.refAutorizacionAduana) { <p class="meta">Autorización de Aduanas: {{ v.refAutorizacionAduana }}</p> }
          @if (v.motivo) { <p class="meta">Motivo: {{ v.motivo }}</p> }
        </article>
      }
      @if (versiones().length === 0 && !error()) { <p class="nota">Esta recepción no tiene comprobante.</p> }
    </section>
  `,
  styles: `
    .pagina { padding: 24px; } .tarjeta, .version { border: 1px solid #c8c8c8; border-radius: 8px; padding: 16px; margin: 16px 0; }
    .version.anulada { opacity: .65; } .version header { display: flex; gap: 12px; align-items: baseline; flex-wrap: wrap; }
    .estado { border: 1px solid currentColor; border-radius: 12px; padding: 0 8px; font-size: .85em; }
    .form { display: flex; flex-wrap: wrap; gap: 12px; align-items: flex-start; } .ancho { flex: 1 1 100%; }
    .acciones { display: flex; gap: 8px; } .meta { opacity: .75; font-size: .9em; } .nota { opacity: .75; }
    .error { color: #b3261e; } .ok { color: #1b6e2d; }
    @media (max-width: 720px) { .pagina { padding: 12px; } }
  `,
})
export class ComprobanteVersiones implements OnInit {
  private readonly api = inject(ComprobantesService);
  protected readonly recepcionId = inject(ActivatedRoute).snapshot.paramMap.get('id') ?? '';
  protected readonly puedeReemplazar = inject(AuthStore).tieneRol('JEFE_OPERACIONES', 'ENCARGADO_DOCUMENTAL');
  protected readonly etiqueta = etiquetaEstado;
  protected readonly maxRef = MAX_REFERENCIA;
  protected readonly maxMotivo = MAX_MOTIVO;

  protected readonly versiones = signal<ComprobanteVersion[]>([]);
  protected readonly error = signal<string | null>(null);
  protected readonly mensaje = signal<string | null>(null);
  protected readonly formAbierto = signal(false);
  protected readonly enviando = signal(false);
  protected ref = '';
  protected motivo = '';
  protected tipoPeso: 'VERIFICADO' | 'DOCUMENTAL' = 'DOCUMENTAL';
  protected pesoKg: number | null = null;
  protected bultos: number | null = null;

  ngOnInit(): void {
    this.cargar();
  }

  protected actual(): ComprobanteVersion | null {
    return vigente(this.versiones());
  }

  protected abrir(a: ComprobanteVersion): void {
    this.ref = '';
    this.motivo = '';
    this.tipoPeso = a.tipoPeso;
    this.pesoKg = a.pesoKg;
    this.bultos = a.bultos;
    this.mensaje.set(null);
    this.formAbierto.set(true);
  }

  protected valido(a: ComprobanteVersion): boolean {
    return reemplazoValido(a, this.ref, this.motivo, this.tipoPeso, this.pesoKg, this.bultos);
  }

  protected enviar(a: ComprobanteVersion): void {
    this.enviando.set(true);
    this.error.set(null);
    this.api
      .reemplazar(a.id, {
        refAutorizacionAduana: this.ref.trim(),
        motivo: this.motivo.trim(),
        tipoPeso: this.tipoPeso,
        pesoKg: this.pesoKg as number,
        bultos: this.bultos as number,
      })
      .subscribe({
        next: (n) => {
          this.enviando.set(false);
          this.formAbierto.set(false);
          this.mensaje.set(`Comprobante ${n.numero} reemplazado: ahora está en la versión ${n.version}.`);
          this.cargar();
        },
        error: (e) => {
          this.enviando.set(false);
          this.error.set(mensajeError(e));
        },
      });
  }

  private cargar(): void {
    this.api.versiones(this.recepcionId).subscribe({
      next: (v) => this.versiones.set(v),
      error: (e) => this.error.set(mensajeError(e)),
    });
  }
}
