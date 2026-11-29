import { Component, OnInit, inject, signal } from '@angular/core';
import { FormArray, FormBuilder, NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatPaginatorModule, PageEvent } from '@angular/material/paginator';
import { MatSelectModule } from '@angular/material/select';
import { MatSnackBar } from '@angular/material/snack-bar';
import { MatTableModule } from '@angular/material/table';
import { Router, RouterLink } from '@angular/router';
import { AuthStore } from '../../core/auth.store';
import { ClientesService } from '../../core/catalogos.service';
import { DocumentosService } from '../../core/documentos.service';
import { mensajeError } from '../../core/errores';
import { etiquetaEstado } from '../../core/etiquetas';
import { Cliente, Documento, ESTADOS_ADUANEROS, TIPOS_OPERACION } from '../../core/models';

function nuevaCasa(fb: NonNullableFormBuilder) {
  return fb.group({
    numero: ['', [Validators.required, Validators.maxLength(30)]],
    clienteId: ['', [Validators.required]],
    bultosDeclarados: [1, [Validators.required, Validators.min(1)]],
    pesoDeclaradoKg: [0.01, [Validators.required, Validators.min(0.01)]],
  });
}
type CasaForm = ReturnType<typeof nuevaCasa>;

@Component({
  selector: 'app-documentos',
  imports: [
    ReactiveFormsModule,
    RouterLink,
    MatTableModule,
    MatPaginatorModule,
    MatButtonModule,
    MatFormFieldModule,
    MatInputModule,
    MatSelectModule,
  ],
  template: `
    <section class="pagina">
      <header class="cabecera">
        <h1>Documentos de transporte</h1>
        @if (puedeEscribir) {
          <button mat-flat-button type="button" (click)="abrirNuevo()">Nuevo MASTER con HOUSE</button>
        }
      </header>

      <form class="filtros" (submit)="$event.preventDefault(); buscar()">
        <mat-form-field appearance="outline">
          <mat-label>Número de BL</mat-label>
          <input matInput [value]="q()" (input)="q.set($any($event.target).value)" />
        </mat-form-field>
        <mat-form-field appearance="outline">
          <mat-label>Tipo</mat-label>
          <mat-select [value]="tipoFiltro()" (selectionChange)="tipoFiltro.set($event.value)">
            <mat-option value="">Todos</mat-option>
            <mat-option value="MASTER">MASTER</mat-option>
            <mat-option value="HOUSE">HOUSE</mat-option>
          </mat-select>
        </mat-form-field>
        <mat-form-field appearance="outline">
          <mat-label>Estado aduanero</mat-label>
          <mat-select [value]="estadoFiltro()" (selectionChange)="estadoFiltro.set($event.value)">
            <mat-option value="">Todos</mat-option>
            @for (e of estados; track e) {
              <mat-option [value]="e">{{ etiqueta(e) }}</mat-option>
            }
          </mat-select>
        </mat-form-field>
        <button mat-button type="submit">Buscar</button>
      </form>

      @if (formAbierto()) {
        <form class="formulario" [formGroup]="form" (ngSubmit)="guardar()">
          <h2>Nuevo MASTER con sus HOUSE</h2>
          <p class="nota">Sin HOUSE crea un BL único (contenedor completo).</p>

          <fieldset formGroupName="master">
            <legend>MASTER</legend>
            <div class="rejilla">
              <mat-form-field appearance="outline">
                <mat-label>Número de BL</mat-label>
                <input matInput formControlName="numero" maxlength="30" />
              </mat-form-field>
              <mat-form-field appearance="outline">
                <mat-label>Cliente (consignatario)</mat-label>
                <mat-select formControlName="clienteId">
                  @for (c of clientes(); track c.id) {
                    <mat-option [value]="c.id">{{ c.razonSocial }} ({{ c.rut }})</mat-option>
                  }
                </mat-select>
              </mat-form-field>
              <mat-form-field appearance="outline">
                <mat-label>Agente (opcional)</mat-label>
                <mat-select formControlName="agenteId">
                  <mat-option value="">Sin agente</mat-option>
                  @for (c of clientes(); track c.id) {
                    <mat-option [value]="c.id">{{ c.razonSocial }}</mat-option>
                  }
                </mat-select>
              </mat-form-field>
              <mat-form-field appearance="outline">
                <mat-label>Operación</mat-label>
                <mat-select formControlName="tipoOperacion">
                  @for (t of operaciones; track t) {
                    <mat-option [value]="t">{{ t }}</mat-option>
                  }
                </mat-select>
              </mat-form-field>
              <mat-form-field appearance="outline">
                <mat-label>Bultos declarados</mat-label>
                <input matInput type="number" formControlName="bultosDeclarados" />
              </mat-form-field>
              <mat-form-field appearance="outline">
                <mat-label>Peso declarado (kg)</mat-label>
                <input matInput type="number" step="0.01" formControlName="pesoDeclaradoKg" />
              </mat-form-field>
              <mat-form-field appearance="outline">
                <mat-label>Volumen m³ (opcional)</mat-label>
                <input matInput type="number" step="0.001" formControlName="volumenDeclaradoM3" />
              </mat-form-field>
              <mat-form-field appearance="outline">
                <mat-label>Valor CIF USD (opcional)</mat-label>
                <input matInput type="number" step="0.01" formControlName="valorCifUsd" />
              </mat-form-field>
              <mat-form-field appearance="outline">
                <mat-label>Manifiesto (opcional)</mat-label>
                <input matInput formControlName="manifiesto" maxlength="30" />
              </mat-form-field>
              <mat-form-field appearance="outline">
                <mat-label>Naviera (opcional)</mat-label>
                <input matInput formControlName="naviera" maxlength="60" />
              </mat-form-field>
              <mat-form-field appearance="outline">
                <mat-label>Nave / viaje (opcional)</mat-label>
                <input matInput formControlName="naveViaje" maxlength="60" />
              </mat-form-field>
              <mat-form-field appearance="outline">
                <mat-label>Arribo estimado (opcional)</mat-label>
                <input matInput type="date" formControlName="fechaArriboEstimada" />
              </mat-form-field>
            </div>
          </fieldset>

          <fieldset>
            <legend>HOUSE ({{ houses.length }})</legend>
            <div formArrayName="houses">
              @for (h of houses.controls; track $index; let i = $index) {
                <div class="casa" [formGroupName]="i">
                  <mat-form-field appearance="outline">
                    <mat-label>Número HOUSE</mat-label>
                    <input matInput formControlName="numero" maxlength="30" />
                  </mat-form-field>
                  <mat-form-field appearance="outline">
                    <mat-label>Cliente</mat-label>
                    <mat-select formControlName="clienteId">
                      @for (c of clientes(); track c.id) {
                        <mat-option [value]="c.id">{{ c.razonSocial }}</mat-option>
                      }
                    </mat-select>
                  </mat-form-field>
                  <mat-form-field appearance="outline">
                    <mat-label>Bultos</mat-label>
                    <input matInput type="number" formControlName="bultosDeclarados" />
                  </mat-form-field>
                  <mat-form-field appearance="outline">
                    <mat-label>Peso (kg)</mat-label>
                    <input matInput type="number" step="0.01" formControlName="pesoDeclaradoKg" />
                  </mat-form-field>
                  <button mat-button type="button" (click)="quitarCasa(i)" [attr.aria-label]="'Quitar HOUSE ' + (i + 1)">
                    Quitar
                  </button>
                </div>
              }
            </div>
            <button mat-stroked-button type="button" (click)="agregarCasa()">Agregar HOUSE</button>
            @if (houses.length > 0) {
              <p [class.error]="excede()" [attr.role]="excede() ? 'alert' : null">
                HOUSE suman {{ totalBultos() }} bultos y {{ totalKilos() }} kg; el MASTER declara
                {{ masterBultos() }} bultos y {{ masterKilos() }} kg.
                @if (excede()) { Los HOUSE no pueden superar al MASTER. }
              </p>
            }
          </fieldset>

          @if (error()) {
            <p class="error" role="alert">{{ error() }}</p>
          }
          <div class="acciones">
            <button mat-flat-button type="submit" [disabled]="form.invalid || excede() || guardando()">Guardar</button>
            <button mat-button type="button" (click)="cerrar()">Cancelar</button>
          </div>
        </form>
      }

      <table mat-table [dataSource]="documentos()" class="tabla">
        <ng-container matColumnDef="numero">
          <th mat-header-cell *matHeaderCellDef>BL</th>
          <td mat-cell *matCellDef="let d">{{ d.numero }}</td>
        </ng-container>
        <ng-container matColumnDef="tipo">
          <th mat-header-cell *matHeaderCellDef>Tipo</th>
          <td mat-cell *matCellDef="let d">{{ d.tipo }}</td>
        </ng-container>
        <ng-container matColumnDef="cliente">
          <th mat-header-cell *matHeaderCellDef>Cliente</th>
          <td mat-cell *matCellDef="let d">{{ d.clienteNombre ?? '—' }}</td>
        </ng-container>
        <ng-container matColumnDef="bultos">
          <th mat-header-cell *matHeaderCellDef>Bultos</th>
          <td mat-cell *matCellDef="let d">{{ d.bultosDeclarados }}</td>
        </ng-container>
        <ng-container matColumnDef="peso">
          <th mat-header-cell *matHeaderCellDef>Peso (kg)</th>
          <td mat-cell *matCellDef="let d">{{ d.pesoDeclaradoKg }}</td>
        </ng-container>
        <ng-container matColumnDef="estado">
          <th mat-header-cell *matHeaderCellDef>Estado aduanero</th>
          <td mat-cell *matCellDef="let d">{{ etiqueta(d.estadoAduanero) }}</td>
        </ng-container>
        <ng-container matColumnDef="acciones">
          <th mat-header-cell *matHeaderCellDef>Acciones</th>
          <td mat-cell *matCellDef="let d">
            <a mat-button [routerLink]="['/documentos', d.id]">Ver</a>
          </td>
        </ng-container>
        <tr mat-header-row *matHeaderRowDef="columnas"></tr>
        <tr mat-row *matRowDef="let fila; columns: columnas"></tr>
      </table>
      @if (documentos().length === 0) {
        <p class="nota">No hay documentos que mostrar.</p>
      }
      <mat-paginator [length]="total()" [pageSize]="tamano" [pageIndex]="pagina()" [pageSizeOptions]="[10, 20, 50]" (page)="cambiarPagina($event)" />
    </section>
  `,
  styles: `
    .pagina { padding: 24px; }
    .cabecera { display: flex; justify-content: space-between; align-items: center; flex-wrap: wrap; gap: 8px; }
    .filtros { display: flex; gap: 12px; align-items: baseline; flex-wrap: wrap; }
    .formulario { margin: 16px 0 24px; max-width: 980px; }
    fieldset { border: 1px solid rgba(127,127,127,.35); border-radius: 8px; margin: 12px 0; padding: 8px 12px; }
    .rejilla { display: grid; grid-template-columns: repeat(auto-fit, minmax(210px, 1fr)); gap: 4px 12px; }
    .casa { display: grid; grid-template-columns: 1.2fr 1.5fr .7fr .8fr auto; gap: 8px; align-items: baseline; }
    .acciones { display: flex; gap: 8px; }
    .nota { opacity: .75; }
    .error { color: #b3261e; margin: 4px 0; }
    .tabla { width: 100%; }
    @media (max-width: 720px) {
      .pagina { padding: 12px; }
      .tabla { display: block; overflow-x: auto; }
      .casa { grid-template-columns: 1fr 1fr; }
    }
  `,
})
export class Documentos implements OnInit {
  private readonly servicio = inject(DocumentosService);
  private readonly clientesApi = inject(ClientesService);
  private readonly aviso = inject(MatSnackBar);
  private readonly router = inject(Router);
  private readonly fb = inject(FormBuilder).nonNullable;
  protected readonly puedeEscribir = inject(AuthStore).tieneRol('ENCARGADO_DOCUMENTAL', 'JEFE_OPERACIONES');

  protected readonly estados = ESTADOS_ADUANEROS;
  protected readonly operaciones = TIPOS_OPERACION;
  protected readonly etiqueta = etiquetaEstado;
  protected readonly columnas = ['numero', 'tipo', 'cliente', 'bultos', 'peso', 'estado', 'acciones'];

  protected readonly documentos = signal<Documento[]>([]);
  protected readonly clientes = signal<Cliente[]>([]);
  protected readonly total = signal(0);
  protected readonly pagina = signal(0);
  protected tamano = 20;
  protected readonly q = signal('');
  protected readonly tipoFiltro = signal('');
  protected readonly estadoFiltro = signal('');

  protected readonly formAbierto = signal(false);
  protected readonly guardando = signal(false);
  protected readonly error = signal<string | null>(null);

  protected readonly houses = new FormArray<CasaForm>([]);
  protected readonly form = this.fb.group({
    master: this.fb.group({
      numero: ['', [Validators.required, Validators.maxLength(30)]],
      clienteId: ['', [Validators.required]],
      agenteId: [''],
      tipoOperacion: ['IMPORTACION', [Validators.required]],
      bultosDeclarados: [1, [Validators.required, Validators.min(1)]],
      pesoDeclaradoKg: [0.01, [Validators.required, Validators.min(0.01)]],
      volumenDeclaradoM3: [null as number | null, [Validators.min(0.001)]],
      valorCifUsd: [null as number | null, [Validators.min(0)]],
      manifiesto: [''],
      naviera: [''],
      naveViaje: [''],
      fechaArriboEstimada: [''],
    }),
    houses: this.houses,
  });

  ngOnInit(): void {
    this.cargar();
    // Los clientes solo hacen falta para el formulario de alta (y portería no puede listarlos).
    if (this.puedeEscribir) {
      this.clientesApi.listar('', true, 0, 100).subscribe({
        next: (p) => this.clientes.set(p.content),
        error: () => this.clientes.set([]),
      });
    }
  }

  protected buscar(): void {
    this.pagina.set(0);
    this.cargar();
  }

  protected cambiarPagina(e: PageEvent): void {
    this.pagina.set(e.pageIndex);
    this.tamano = e.pageSize;
    this.cargar();
  }

  protected abrirNuevo(): void {
    this.houses.clear();
    this.form.controls.master.reset({
      numero: '', clienteId: '', agenteId: '', tipoOperacion: 'IMPORTACION', bultosDeclarados: 1,
      pesoDeclaradoKg: 0.01, volumenDeclaradoM3: null, valorCifUsd: null, manifiesto: '', naviera: '',
      naveViaje: '', fechaArriboEstimada: '',
    });
    this.error.set(null);
    this.formAbierto.set(true);
  }

  protected cerrar(): void {
    this.formAbierto.set(false);
    this.error.set(null);
  }

  protected agregarCasa(): void {
    this.houses.push(nuevaCasa(this.fb));
  }

  protected quitarCasa(i: number): void {
    this.houses.removeAt(i);
  }

  protected totalBultos(): number {
    return this.houses.controls.reduce((a, c) => a + Number(c.controls.bultosDeclarados.value || 0), 0);
  }

  protected totalKilos(): number {
    const suma = this.houses.controls.reduce((a, c) => a + Number(c.controls.pesoDeclaradoKg.value || 0), 0);
    return Math.round(suma * 100) / 100;
  }

  protected masterBultos(): number {
    return Number(this.form.controls.master.controls.bultosDeclarados.value || 0);
  }

  protected masterKilos(): number {
    return Number(this.form.controls.master.controls.pesoDeclaradoKg.value || 0);
  }

  protected excede(): boolean {
    return this.totalBultos() > this.masterBultos() || this.totalKilos() > this.masterKilos() + 1e-9;
  }

  protected guardar(): void {
    if (this.form.invalid || this.excede() || this.guardando()) return;
    const m = this.form.controls.master.getRawValue();
    const texto = (v: string) => v.trim() || null;
    this.guardando.set(true);
    this.error.set(null);
    this.servicio
      .crearConsolidado({
        master: {
          numero: m.numero.trim(),
          tipo: 'MASTER',
          documentoPadreId: null,
          clienteId: m.clienteId,
          agenteId: m.agenteId || null,
          manifiesto: texto(m.manifiesto),
          naviera: texto(m.naviera),
          naveViaje: texto(m.naveViaje),
          tipoOperacion: m.tipoOperacion,
          bultosDeclarados: Number(m.bultosDeclarados),
          pesoDeclaradoKg: Number(m.pesoDeclaradoKg),
          volumenDeclaradoM3: m.volumenDeclaradoM3 ?? null,
          valorCifUsd: m.valorCifUsd ?? null,
          fechaArriboEstimada: m.fechaArriboEstimada || null,
        },
        houses: this.houses.controls.map((c) => {
          const h = c.getRawValue();
          return {
            numero: h.numero.trim(),
            clienteId: h.clienteId,
            bultosDeclarados: Number(h.bultosDeclarados),
            pesoDeclaradoKg: Number(h.pesoDeclaradoKg),
            volumenDeclaradoM3: null,
            valorCifUsd: null,
          };
        }),
      })
      .subscribe({
        next: (detalle) => {
          this.guardando.set(false);
          this.aviso.open('Documento creado.', 'Cerrar', { duration: 3000 });
          void this.router.navigate(['/documentos', detalle.documento.id]);
        },
        error: (e: unknown) => {
          this.guardando.set(false);
          this.error.set(mensajeError(e));
        },
      });
  }

  private cargar(): void {
    this.servicio.listar(this.q().trim(), this.tipoFiltro(), this.estadoFiltro(), this.pagina(), this.tamano).subscribe({
      next: (p) => {
        this.documentos.set(p.content);
        this.total.set(p.totalElements);
      },
      error: (e: unknown) => this.aviso.open(mensajeError(e), 'Cerrar', { duration: 6000 }),
    });
  }
}
