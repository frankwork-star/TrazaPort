import { DatePipe } from '@angular/common';
import { Component, OnInit, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSnackBar } from '@angular/material/snack-bar';
import { Observable } from 'rxjs';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { AuthStore } from '../../core/auth.store';
import { DocumentosService } from '../../core/documentos.service';
import { mensajeError } from '../../core/errores';
import { etiquetaEstado } from '../../core/etiquetas';
import { DocumentoDetalle } from '../../core/models';

@Component({
  selector: 'app-documento-detalle',
  imports: [DatePipe, ReactiveFormsModule, RouterLink, MatButtonModule, MatFormFieldModule, MatInputModule],
  template: `
    <section class="pagina">
      <a mat-button routerLink="/documentos">← Documentos</a>

      @if (cargando()) {
        <p>Cargando…</p>
      } @else if (errorCarga()) {
        <p class="error" role="alert">{{ errorCarga() }}</p>
      } @else if (detalle(); as d) {
        <header class="cabecera">
          <h1>{{ d.documento.tipo }} {{ d.documento.numero }}</h1>
          <span class="estado">{{ etiqueta(d.documento.estadoAduanero) }}</span>
        </header>

        <dl class="datos">
          <div><dt>Cliente</dt><dd>{{ d.documento.clienteNombre ?? '—' }}</dd></div>
          <div><dt>Operación</dt><dd>{{ d.documento.tipoOperacion }}</dd></div>
          <div><dt>Bultos declarados</dt><dd>{{ d.documento.bultosDeclarados }}</dd></div>
          <div><dt>Peso declarado</dt><dd>{{ d.documento.pesoDeclaradoKg }} kg</dd></div>
          <div><dt>Naviera</dt><dd>{{ d.documento.naviera ?? '—' }}</dd></div>
          <div><dt>Nave / viaje</dt><dd>{{ d.documento.naveViaje ?? '—' }}</dd></div>
          <div><dt>Manifiesto</dt><dd>{{ d.documento.manifiesto ?? '—' }}</dd></div>
          <div><dt>Arribo estimado</dt><dd>{{ d.documento.fechaArriboEstimada ? (d.documento.fechaArriboEstimada | date: 'dd-MM-yyyy') : '—' }}</dd></div>
          @if (d.padreNumero) {
            <div><dt>MASTER</dt><dd>
              <a [routerLink]="['/documentos', d.documento.documentoPadreId]">{{ d.padreNumero }}</a>
            </dd></div>
          }
        </dl>

        @if (d.documento.tipo === 'MASTER') {
          <h2>HOUSE ({{ d.hijos.length }})</h2>
          @if (d.hijos.length > 0) {
            <table class="simple">
              <thead><tr><th>BL</th><th>Cliente</th><th>Bultos</th><th>Peso (kg)</th><th>Estado</th><th></th></tr></thead>
              <tbody>
                @for (h of d.hijos; track h.id) {
                  <tr>
                    <td>{{ h.numero }}</td>
                    <td>{{ h.clienteNombre ?? '—' }}</td>
                    <td>{{ h.bultosDeclarados }}</td>
                    <td>{{ h.pesoDeclaradoKg }}</td>
                    <td>{{ etiqueta(h.estadoAduanero) }}</td>
                    <td><a mat-button [routerLink]="['/documentos', h.id]">Ver</a></td>
                  </tr>
                }
              </tbody>
            </table>
            <p class="nota">
              Por declarar en HOUSE: {{ d.documento.bultosDeclarados - d.bultosEnHijos }} bultos y
              {{ restoKilos(d) }} kg.
            </p>
          } @else {
            <p class="nota">Sin HOUSE: es un BL único (contenedor completo).</p>
          }

          <h2>Contenedores ({{ d.contenedores.length }})</h2>
          @if (d.contenedores.length > 0) {
            <ul>
              @for (c of d.contenedores; track c.id) {
                <li>{{ c.numero }} · {{ c.tipoTamano ?? 'sin tipo' }} · {{ etiqueta(c.estado) }}</li>
              }
            </ul>
          } @else {
            <p class="nota">Aún no hay contenedores vinculados.</p>
          }
        }

        <h2>Autorización de retiro</h2>
        @if (!retirable(d)) {
          <p class="nota">Este MASTER tiene HOUSE: la autorización se registra en cada HOUSE.</p>
        } @else {
          <dl class="datos">
            <div><dt>Referencia aduanera</dt><dd>{{ d.documento.autorizacionRef ?? '—' }}</dd></div>
            <div><dt>Fecha</dt><dd>{{ d.documento.autorizacionFecha ? (d.documento.autorizacionFecha | date: 'dd-MM-yyyy') : '—' }}</dd></div>
            <div><dt>Registrada</dt><dd>{{ d.documento.autorizacionRegistradaPor ? 'Sí' : 'No' }}</dd></div>
            <div><dt>Confirmada (segundo control)</dt><dd>{{ d.documento.autorizacionConfirmadaPor ? 'Sí' : 'No' }}</dd></div>
          </dl>

          @if (d.documento.estadoAduanero === 'LIBERADO') {
            <p class="ok">Documento liberado con doble control.</p>
          } @else if (d.documento.estadoAduanero === 'PENDIENTE_DESTINACION') {
            @if (puedeRegistrar) {
              <form class="formulario" [formGroup]="form" (ngSubmit)="registrar()">
                <h3>{{ d.documento.autorizacionRef ? 'Reemplazar registro' : 'Registrar autorización' }}</h3>
                <mat-form-field appearance="outline">
                  <mat-label>Referencia del documento aduanero</mat-label>
                  <input matInput formControlName="ref" maxlength="60" />
                </mat-form-field>
                <mat-form-field appearance="outline">
                  <mat-label>Fecha del documento</mat-label>
                  <input matInput type="date" formControlName="fecha" [max]="hoy" />
                </mat-form-field>
                <div><button mat-flat-button type="submit" [disabled]="form.invalid || enviando()">Registrar</button></div>
              </form>
            }
            @if (puedeConfirmar && d.documento.autorizacionRegistradaPor) {
              @if (d.documento.autorizacionRegistradaPor === auth.usuario()?.id) {
                <p class="nota">Tú registraste esta autorización: debe confirmarla otro jefe.</p>
              }
              <button mat-flat-button type="button" (click)="confirmar()"
                [disabled]="enviando() || d.documento.autorizacionRegistradaPor === auth.usuario()?.id">
                Confirmar autorización
              </button>
            }
            @if (!d.documento.autorizacionRegistradaPor) {
              <p class="nota">Pendiente: el encargado documental debe registrar la autorización.</p>
            } @else if (!d.documento.autorizacionConfirmadaPor) {
              <p class="nota">Pendiente: falta la confirmación de un jefe de operaciones distinto.</p>
            }
          } @else {
            <p class="error">El documento está retenido: no admite autorización.</p>
          }
          @if (errorAccion()) {
            <p class="error" role="alert">{{ errorAccion() }}</p>
          }
        }
      }
    </section>
  `,
  styles: `
    .pagina { padding: 24px; max-width: 980px; }
    .cabecera { display: flex; align-items: baseline; gap: 16px; flex-wrap: wrap; }
    .estado { padding: 2px 10px; border: 1px solid currentColor; border-radius: 12px; font-size: .9em; }
    .datos { display: grid; grid-template-columns: repeat(auto-fit, minmax(210px, 1fr)); gap: 8px 16px; margin: 12px 0; }
    dt { opacity: .7; font-size: .85em; }
    dd { margin: 0; }
    .simple { width: 100%; border-collapse: collapse; }
    .simple th, .simple td { text-align: left; padding: 6px 8px; border-bottom: 1px solid rgba(127,127,127,.3); }
    .formulario { display: grid; gap: 8px; max-width: 420px; margin: 12px 0; }
    .nota { opacity: .8; }
    .ok { color: #1b6e2d; font-weight: 600; }
    .error { color: #b3261e; }
    @media (max-width: 720px) { .pagina { padding: 12px; } .simple { display: block; overflow-x: auto; } }
  `,
})
export class DocumentoDetalleComponent implements OnInit {
  private readonly servicio = inject(DocumentosService);
  private readonly route = inject(ActivatedRoute);
  private readonly aviso = inject(MatSnackBar);
  private readonly fb = inject(FormBuilder).nonNullable;
  protected readonly auth = inject(AuthStore);

  protected readonly puedeRegistrar = this.auth.tieneRol('ENCARGADO_DOCUMENTAL');
  protected readonly puedeConfirmar = this.auth.tieneRol('JEFE_OPERACIONES');
  protected readonly etiqueta = etiquetaEstado;
  protected readonly hoy = new Date().toISOString().slice(0, 10);

  protected readonly detalle = signal<DocumentoDetalle | null>(null);
  protected readonly cargando = signal(true);
  protected readonly errorCarga = signal<string | null>(null);
  protected readonly errorAccion = signal<string | null>(null);
  protected readonly enviando = signal(false);

  protected readonly form = this.fb.group({
    ref: ['', [Validators.required, Validators.maxLength(60)]],
    fecha: [this.hoy, [Validators.required]],
  });

  private id = '';

  ngOnInit(): void {
    // La pantalla se reutiliza al ir de un documento a otro: hay que reaccionar al cambio de id.
    this.route.paramMap.subscribe((p) => {
      this.id = p.get('id') ?? '';
      this.cargando.set(true);
      this.errorCarga.set(null);
      this.errorAccion.set(null);
      this.cargar();
    });
  }

  /** Se autoriza un HOUSE, o un MASTER sin HOUSE (BL único). */
  protected retirable(d: DocumentoDetalle): boolean {
    return d.documento.tipo === 'HOUSE' || d.hijos.length === 0;
  }

  protected restoKilos(d: DocumentoDetalle): number {
    return Math.round((d.documento.pesoDeclaradoKg - d.pesoEnHijosKg) * 100) / 100;
  }

  protected registrar(): void {
    if (this.form.invalid || this.enviando()) return;
    const { ref, fecha } = this.form.getRawValue();
    this.ejecutar(this.servicio.registrarAutorizacion(this.id, ref.trim(), fecha), 'Autorización registrada.');
  }

  protected confirmar(): void {
    if (this.enviando()) return;
    this.ejecutar(this.servicio.confirmarAutorizacion(this.id), 'Autorización confirmada: documento liberado.');
  }

  private ejecutar(peticion: Observable<unknown>, mensaje: string): void {
    this.enviando.set(true);
    this.errorAccion.set(null);
    peticion.subscribe({
      next: () => {
        this.enviando.set(false);
        this.aviso.open(mensaje, 'Cerrar', { duration: 4000 });
        this.cargar();
      },
      error: (e: unknown) => {
        this.enviando.set(false);
        this.errorAccion.set(mensajeError(e));
      },
    });
  }

  private cargar(): void {
    this.servicio.obtener(this.id).subscribe({
      next: (d) => {
        this.detalle.set(d);
        this.cargando.set(false);
      },
      error: (e: unknown) => {
        this.errorCarga.set(mensajeError(e));
        this.cargando.set(false);
      },
    });
  }
}
