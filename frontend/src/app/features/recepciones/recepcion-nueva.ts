import { Component, computed, inject, signal } from '@angular/core';
import { FormArray, FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { Router, RouterLink } from '@angular/router';
import { DocumentosService } from '../../core/documentos.service';
import { mensajeError } from '../../core/errores';
import { etiquetaEstado } from '../../core/etiquetas';
import { Contenedor, Documento } from '../../core/models';
import { RecepcionSolicitud, RecepcionesService, UnidadSolicitud } from '../../core/recepciones.service';

/** Recepción en 4 pasos: documento y contenedor → transporte → unidades → confirmar. */
@Component({
  selector: 'app-recepcion-nueva',
  imports: [ReactiveFormsModule, RouterLink, MatButtonModule, MatFormFieldModule, MatInputModule, MatSelectModule],
  template: `
    <section class="pagina">
      <header class="cabecera">
        <h1>Nueva recepción</h1>
        <a mat-button routerLink="/recepciones">Cancelar</a>
      </header>
      <ol class="pasos" aria-label="Pasos">
        @for (n of nombres; track n; let i = $index) {
          <li [class.actual]="paso() === i + 1" [attr.aria-current]="paso() === i + 1 ? 'step' : null">{{ i + 1 }}. {{ n }}</li>
        }
      </ol>

      @if (error()) { <p class="error" role="alert">{{ error() }}</p> }

      @if (paso() === 1) {
        <div class="bloque">
          <form class="filtros" (submit)="$event.preventDefault(); buscarDocs()">
            <mat-form-field appearance="outline">
              <mat-label>Buscar HOUSE o BL</mat-label>
              <input matInput [value]="q()" (input)="q.set($any($event.target).value)" />
            </mat-form-field>
            <button mat-button type="submit">Buscar</button>
          </form>
          @for (d of docs(); track d.id) {
            <button type="button" class="opcion" [class.sel]="doc()?.id === d.id" (click)="elegirDoc(d)">
              <strong>{{ d.numero }}</strong> · {{ d.tipo }} · {{ d.clienteNombre }} · {{ d.bultosDeclarados }} bultos ·
              {{ d.pesoDeclaradoKg }} kg · {{ etiqueta(d.estadoAduanero) }}
            </button>
          }
          @if (docs().length === 0) { <p class="nota">Busca el documento contra el que llega la carga.</p> }
          @if (doc(); as d) {
            <mat-form-field appearance="outline">
              <mat-label>Contenedor (opcional)</mat-label>
              <mat-select [value]="contenedorId()" (selectionChange)="contenedorId.set($event.value)">
                <mat-option value="">Sin contenedor (carga suelta)</mat-option>
                @for (c of contenedores(); track c.id) {
                  <mat-option [value]="c.id">{{ c.numero }} · {{ etiqueta(c.estado) }}</mat-option>
                }
              </mat-select>
            </mat-form-field>
          }
        </div>
      }

      @if (paso() === 2) {
        <form class="bloque formulario" [formGroup]="transporte">
          <mat-form-field appearance="outline">
            <mat-label>Patente del camión</mat-label>
            <input matInput formControlName="patenteCamion" maxlength="10" />
            @if (transporte.controls.patenteCamion.invalid && transporte.controls.patenteCamion.touched) {
              <mat-error>De 4 a 10 letras, números o guion.</mat-error>
            }
          </mat-form-field>
          <mat-form-field appearance="outline">
            <mat-label>Nombre del conductor</mat-label>
            <input matInput formControlName="nombreConductor" maxlength="100" />
          </mat-form-field>
          <mat-form-field appearance="outline">
            <mat-label>RUT del conductor (opcional)</mat-label>
            <input matInput formControlName="rutConductor" maxlength="12" />
          </mat-form-field>
          <mat-form-field appearance="outline">
            <mat-label>Sello recibido (opcional)</mat-label>
            <input matInput formControlName="selloRecibido" maxlength="30" />
          </mat-form-field>
          <mat-form-field appearance="outline">
            <mat-label>Fecha y hora real (solo si registras con retraso)</mat-label>
            <input matInput type="datetime-local" formControlName="fechaHoraEvento" />
          </mat-form-field>
        </form>
      }

      @if (paso() === 3) {
        <div class="bloque">
          <p class="nota">Cada fila es una unidad con su propia etiqueta. Los totales se calculan solos.</p>
          @for (g of unidades.controls; track g; let i = $index) {
            <form class="unidad" [formGroup]="g">
              <mat-form-field appearance="outline"><mat-label>Descripción</mat-label><input matInput formControlName="descripcion" /></mat-form-field>
              <mat-form-field appearance="outline"><mat-label>Tipo</mat-label>
                <mat-select formControlName="tipo">
                  @for (t of tipos; track t) { <mat-option [value]="t">{{ etiqueta(t) }}</mat-option> }
                </mat-select>
              </mat-form-field>
              <mat-form-field appearance="outline"><mat-label>Bultos</mat-label><input matInput type="number" min="1" formControlName="bultos" /></mat-form-field>
              <mat-form-field appearance="outline"><mat-label>Peso (kg)</mat-label><input matInput type="number" min="0" step="0.01" formControlName="pesoKg" /></mat-form-field>
              <mat-form-field appearance="outline"><mat-label>Estado físico</mat-label>
                <mat-select formControlName="estadoFisico">
                  <mat-option value="SIN_DANOS">Sin daños</mat-option>
                  <mat-option value="DANADO">Dañada</mat-option>
                </mat-select>
              </mat-form-field>
              <mat-form-field appearance="outline"><mat-label>Código externo (opcional)</mat-label><input matInput formControlName="codigoExterno" /></mat-form-field>
              <button mat-button type="button" (click)="quitar(i)" [disabled]="unidades.length === 1">Quitar</button>
            </form>
          }
          <button mat-stroked-button type="button" (click)="agregar()">Agregar unidad</button>
          <p><strong>Total:</strong> {{ totales().bultos }} bultos · {{ totales().peso }} kg</p>
        </div>
      }

      @if (paso() === 4) {
        <form class="bloque formulario" [formGroup]="cierre">
          <h2>Resumen</h2>
          <p>Documento <strong>{{ doc()?.numero }}</strong> (declarado: {{ doc()?.bultosDeclarados }} bultos, {{ doc()?.pesoDeclaradoKg }} kg)</p>
          <p>Recibido: <strong>{{ totales().bultos }} bultos · {{ totales().peso }} kg</strong> en {{ unidades.length }} unidad(es)</p>
          @if (hayDanos()) { <p class="aviso">Hay unidades dañadas: el peso debe ser verificado y las observaciones son obligatorias.</p> }
          <mat-form-field appearance="outline">
            <mat-label>Tipo de peso</mat-label>
            <mat-select formControlName="tipoPeso">
              <mat-option value="VERIFICADO">Verificado (báscula)</mat-option>
              <mat-option value="DOCUMENTAL">Documental (el del documento)</mat-option>
            </mat-select>
          </mat-form-field>
          <mat-form-field appearance="outline">
            <mat-label>Observaciones</mat-label>
            <textarea matInput rows="3" maxlength="1000" formControlName="observaciones"></textarea>
          </mat-form-field>
          <p class="nota">Si la carga supera lo declarado o falta algo, el sistema lo registra como sobrante o faltante y lo exige en observaciones.</p>
        </form>
      }

      <div class="acciones">
        <button mat-button type="button" (click)="atras()" [disabled]="paso() === 1 || enviando()">Atrás</button>
        @if (paso() < 4) {
          <button mat-flat-button type="button" (click)="siguiente()">Siguiente</button>
        } @else {
          <button mat-flat-button type="button" (click)="confirmar()" [disabled]="enviando()">
            {{ enviando() ? 'Registrando…' : 'Confirmar recepción' }}
          </button>
        }
      </div>
    </section>
  `,
  styles: `
    .pagina { padding: 24px; max-width: 960px; }
    .cabecera { display: flex; justify-content: space-between; align-items: center; }
    .pasos { display: flex; gap: 16px; list-style: none; padding: 0; flex-wrap: wrap; }
    .pasos li { opacity: .6; } .pasos li.actual { opacity: 1; font-weight: 600; border-bottom: 2px solid currentColor; }
    .bloque { display: grid; gap: 8px; margin: 16px 0; }
    .formulario { max-width: 480px; }
    .filtros { display: flex; gap: 12px; align-items: baseline; flex-wrap: wrap; }
    .opcion { text-align: left; padding: 10px 12px; border: 1px solid #8884; border-radius: 8px; background: transparent; color: inherit; cursor: pointer; }
    .opcion.sel { border: 2px solid currentColor; }
    .unidad { display: grid; grid-template-columns: repeat(auto-fit, minmax(150px, 1fr)); gap: 8px; align-items: baseline; border-bottom: 1px solid #8883; }
    .acciones { display: flex; gap: 8px; }
    .error { color: #b3261e; } .aviso { color: #8a5a00; } .nota { opacity: .75; }
    @media (max-width: 720px) { .pagina { padding: 12px; } }
  `,
})
export class RecepcionNueva {
  private readonly fb = inject(FormBuilder).nonNullable;
  private readonly docsApi = inject(DocumentosService);
  private readonly api = inject(RecepcionesService);
  private readonly router = inject(Router);

  protected readonly nombres = ['Documento', 'Transporte', 'Unidades', 'Confirmar'];
  protected readonly tipos = ['PALLET', 'CAJA', 'BULTO'];
  protected readonly etiqueta = etiquetaEstado;

  protected readonly paso = signal(1);
  protected readonly error = signal<string | null>(null);
  protected readonly enviando = signal(false);
  protected readonly q = signal('');
  protected readonly docs = signal<Documento[]>([]);
  protected readonly doc = signal<Documento | null>(null);
  protected readonly contenedores = signal<Contenedor[]>([]);
  protected readonly contenedorId = signal('');

  /** Se genera una sola vez: si el envío se repite, el servidor devuelve la misma recepción. */
  private readonly claveIdempotencia = crypto.randomUUID();

  protected readonly transporte = this.fb.group({
    patenteCamion: ['', [Validators.required, Validators.pattern(/^[A-Za-z0-9-]{4,10}$/)]],
    nombreConductor: ['', [Validators.required, Validators.maxLength(100)]],
    rutConductor: [''],
    selloRecibido: [''],
    fechaHoraEvento: [''],
  });

  protected readonly unidades = new FormArray([this.nuevaUnidad()]);
  private readonly cambios = signal(0);

  protected readonly cierre = this.fb.group({
    tipoPeso: ['DOCUMENTAL' as 'VERIFICADO' | 'DOCUMENTAL'],
    observaciones: [''],
  });

  protected readonly totales = computed(() => {
    this.cambios();
    let bultos = 0;
    let peso = 0;
    for (const g of this.unidades.controls) {
      bultos += Number(g.value.bultos) || 0;
      peso += Number(g.value.pesoKg) || 0;
    }
    return { bultos, peso: Math.round(peso * 100) / 100 };
  });

  protected hayDanos(): boolean {
    return this.unidades.controls.some((g) => g.value.estadoFisico === 'DANADO');
  }

  private nuevaUnidad() {
    return this.fb.group({
      descripcion: ['', [Validators.required, Validators.maxLength(200)]],
      tipo: ['PALLET' as 'PALLET' | 'CAJA' | 'BULTO'],
      bultos: [1, [Validators.required, Validators.min(1)]],
      pesoKg: [0, [Validators.required, Validators.min(0)]],
      estadoFisico: ['SIN_DANOS' as 'SIN_DANOS' | 'DANADO'],
      codigoExterno: [''],
    });
  }

  constructor() {
    this.unidades.valueChanges.subscribe(() => this.cambios.update((n) => n + 1));
  }

  protected agregar(): void {
    this.unidades.push(this.nuevaUnidad());
  }

  protected quitar(i: number): void {
    this.unidades.removeAt(i);
  }

  protected buscarDocs(): void {
    this.docsApi.listar(this.q(), '', '', 0, 10).subscribe({
      next: (p) => {
        this.docs.set(p.content);
        this.error.set(null);
      },
      error: (e) => this.error.set(mensajeError(e)),
    });
  }

  protected elegirDoc(d: Documento): void {
    this.doc.set(d);
    this.contenedorId.set('');
    // El contenedor cuelga del MASTER; para un HOUSE se consulta el documento padre.
    this.docsApi.obtener(d.documentoPadreId ?? d.id).subscribe({
      next: (det) => this.contenedores.set(det.contenedores),
      error: (e) => this.error.set(mensajeError(e)),
    });
  }

  protected atras(): void {
    this.error.set(null);
    this.paso.update((p) => Math.max(1, p - 1));
  }

  protected siguiente(): void {
    this.error.set(null);
    const p = this.paso();
    if (p === 1 && !this.doc()) {
      this.error.set('Elige el documento de la carga.');
      return;
    }
    if (p === 2 && this.transporte.invalid) {
      this.transporte.markAllAsTouched();
      this.error.set('Completa patente y nombre del conductor.');
      return;
    }
    if (p === 3) {
      if (this.unidades.invalid) {
        this.unidades.markAllAsTouched();
        this.error.set('Cada unidad necesita descripción, al menos 1 bulto y un peso válido.');
        return;
      }
      if (this.totales().bultos < 1) {
        this.error.set('Debe haber al menos 1 bulto.');
        return;
      }
    }
    this.paso.set(p + 1);
  }

  protected confirmar(): void {
    const t = this.transporte.getRawValue();
    const c = this.cierre.getRawValue();
    const doc = this.doc();
    if (!doc) {
      return;
    }
    const unidades: UnidadSolicitud[] = this.unidades.controls.map((g) => {
      const v = g.getRawValue() as {
        descripcion: string; tipo: 'PALLET' | 'CAJA' | 'BULTO'; bultos: number; pesoKg: number;
        estadoFisico: 'SIN_DANOS' | 'DANADO'; codigoExterno: string;
      };
      return {
        descripcion: v.descripcion.trim(),
        tipo: v.tipo,
        bultos: Number(v.bultos),
        pesoKg: Number(v.pesoKg),
        volumenM3: null,
        estadoFisico: v.estadoFisico,
        codigoExterno: v.codigoExterno.trim() || null,
      };
    });
    const solicitud: RecepcionSolicitud = {
      documentoId: doc.id,
      contenedorId: this.contenedorId() || null,
      patenteCamion: t.patenteCamion.trim(),
      nombreConductor: t.nombreConductor.trim(),
      rutConductor: t.rutConductor.trim() || null,
      selloRecibido: t.selloRecibido.trim() || null,
      pesoRecibidoKg: this.totales().peso,
      tipoPeso: c.tipoPeso,
      bultosRecibidos: this.totales().bultos,
      observaciones: c.observaciones.trim() || null,
      fechaHoraEvento: t.fechaHoraEvento ? new Date(t.fechaHoraEvento).toISOString() : null,
      unidades,
    };
    this.enviando.set(true);
    this.error.set(null);
    this.api.crear(solicitud, this.claveIdempotencia).subscribe({
      next: (r) => this.router.navigate(['/recepciones', r.id]),
      error: (e) => {
        this.enviando.set(false);
        this.error.set(mensajeError(e));
      },
    });
  }
}
