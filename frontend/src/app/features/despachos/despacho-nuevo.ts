import { Component, OnInit, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { Router, RouterLink } from '@angular/router';
import { AuthStore } from '../../core/auth.store';
import { ClientesService } from '../../core/catalogos.service';
import { DespachosService } from '../../core/despachos.service';
import { mensajeError } from '../../core/errores';
import { etiquetaEstado } from '../../core/etiquetas';
import { InventarioService, Unidad } from '../../core/inventario.service';
import { Cliente } from '../../core/models';

interface Item {
  unidad: Unidad;
  bultos: number;
}

/** Solicitud de despacho: cliente (el personal lo elige; un CLIENTE usa el suyo), unidades y cantidades. */
@Component({
  selector: 'app-despacho-nuevo',
  imports: [FormsModule, RouterLink, MatButtonModule, MatFormFieldModule, MatInputModule, MatSelectModule],
  template: `
    <section class="pagina">
      <header class="cabecera">
        <h1>Nuevo despacho</h1>
        <a mat-button routerLink="/despachos">Cancelar</a>
      </header>
      @if (error()) { <p class="error" role="alert">{{ error() }}</p> }

      @if (!esCliente) {
        <mat-form-field appearance="outline">
          <mat-label>Cliente</mat-label>
          <mat-select [value]="clienteId()" (selectionChange)="elegirCliente($event.value)">
            @for (c of clientes(); track c.id) { <mat-option [value]="c.id">{{ c.razonSocial }}</mat-option> }
          </mat-select>
        </mat-form-field>
      }

      @if (clienteId()) {
        <h2>1. Busca y agrega unidades</h2>
        <form class="filtros" (submit)="$event.preventDefault(); buscar()">
          <mat-form-field appearance="outline">
            <mat-label>Código o descripción (vacío = todas)</mat-label>
            <input matInput [ngModel]="q()" (ngModelChange)="q.set($event)" name="q" />
          </mat-form-field>
          <button mat-button type="submit">Buscar</button>
        </form>
        @for (u of candidatas(); track u.id) {
          <div class="fila">
            <span><strong class="codigo">{{ u.codigo }}</strong> {{ u.descripcion }} · {{ u.bultos }} bultos ·
              {{ etiqueta(u.estadoAduanero) }} · {{ u.ubicacionCodigo ?? 'sin ubicar' }}</span>
            <button mat-stroked-button type="button" (click)="agregar(u)" [disabled]="yaAgregada(u)">
              {{ yaAgregada(u) ? 'Agregada' : 'Agregar' }}
            </button>
          </div>
        }
        @if (buscado() && candidatas().length === 0) { <p class="nota">No hay unidades almacenadas de este cliente con ese criterio.</p> }

        <h2>2. Cantidades a retirar</h2>
        @for (it of items(); track it.unidad.id) {
          <div class="fila">
            <span><strong class="codigo">{{ it.unidad.codigo }}</strong> {{ it.unidad.descripcion }} — disponibles: {{ it.unidad.bultos }}</span>
            <span class="acciones">
              <input class="cant" type="number" min="1" [ngModel]="it.bultos" (ngModelChange)="it.bultos = +$event" [name]="'b' + it.unidad.id" aria-label="Bultos a retirar" />
              <button mat-button type="button" (click)="quitar(it)">Quitar</button>
            </span>
          </div>
        }
        @if (items().length === 0) { <p class="nota">Aún no has agregado unidades.</p> }
        <p class="nota">Si pides más bultos de los disponibles, el sistema lo detectará al validar y bloqueará el despacho.</p>

        <mat-form-field appearance="outline">
          <mat-label>Referencia del documento (opcional)</mat-label>
          <input matInput maxlength="60" [ngModel]="ref()" (ngModelChange)="ref.set($event)" name="ref" />
        </mat-form-field>
        <div class="acciones">
          <button mat-flat-button type="button" (click)="solicitar()" [disabled]="enviando() || items().length === 0">
            {{ enviando() ? 'Enviando…' : 'Solicitar despacho' }}
          </button>
        </div>
      }
    </section>
  `,
  styles: `
    .pagina { padding: 24px; max-width: 900px; }
    .cabecera { display: flex; justify-content: space-between; align-items: center; }
    .filtros { display: flex; gap: 12px; align-items: baseline; flex-wrap: wrap; }
    .fila { display: flex; justify-content: space-between; align-items: center; gap: 12px; padding: 6px 0; border-bottom: 1px solid #8883; flex-wrap: wrap; }
    .codigo { font-family: ui-monospace, monospace; letter-spacing: .05em; }
    .cant { width: 80px; padding: 6px; } .acciones { display: flex; gap: 8px; align-items: center; }
    .error { color: #b3261e; } .nota { opacity: .75; }
    @media (max-width: 720px) { .pagina { padding: 12px; } }
  `,
})
export class DespachoNuevo implements OnInit {
  private readonly inventario = inject(InventarioService);
  private readonly despachos = inject(DespachosService);
  private readonly clientesApi = inject(ClientesService);
  private readonly router = inject(Router);
  private readonly auth = inject(AuthStore);
  protected readonly esCliente = this.auth.tieneRol('CLIENTE');
  protected readonly etiqueta = etiquetaEstado;

  protected readonly clientes = signal<Cliente[]>([]);
  protected readonly clienteId = signal<string>(this.auth.usuario()?.clienteId ?? '');
  protected readonly q = signal('');
  protected readonly candidatas = signal<Unidad[]>([]);
  protected readonly buscado = signal(false);
  protected readonly items = signal<Item[]>([]);
  protected readonly ref = signal('');
  protected readonly enviando = signal(false);
  protected readonly error = signal<string | null>(null);

  /** Una sola clave por pantalla: si se repite el envío, el servidor devuelve el mismo despacho. */
  private readonly claveIdempotencia = crypto.randomUUID();

  ngOnInit(): void {
    if (this.esCliente) {
      this.buscar();
    } else {
      this.clientesApi.listar('', true, 0, 100).subscribe({
        next: (p) => this.clientes.set(p.content),
        error: (e) => this.error.set(mensajeError(e)),
      });
    }
  }

  protected elegirCliente(id: string): void {
    this.clienteId.set(id);
    this.items.set([]);
    this.candidatas.set([]);
    this.buscado.set(false);
    this.buscar();
  }

  protected buscar(): void {
    this.error.set(null);
    this.inventario
      .buscar({ codigo: this.q(), estadoOperativo: 'ALMACENADA', estadoAduanero: '', clienteId: this.clienteId() }, 0, 30)
      .subscribe({
        next: (p) => {
          this.candidatas.set(p.content);
          this.buscado.set(true);
        },
        error: (e) => this.error.set(mensajeError(e)),
      });
  }

  protected yaAgregada(u: Unidad): boolean {
    return this.items().some((i) => i.unidad.id === u.id);
  }

  protected agregar(u: Unidad): void {
    if (!this.yaAgregada(u)) this.items.update((l) => [...l, { unidad: u, bultos: u.bultos }]);
  }

  protected quitar(it: Item): void {
    this.items.update((l) => l.filter((x) => x !== it));
  }

  protected solicitar(): void {
    if (this.items().some((i) => !Number.isInteger(i.bultos) || i.bultos < 1)) {
      this.error.set('Cada unidad debe retirar al menos 1 bulto.');
      return;
    }
    this.enviando.set(true);
    this.error.set(null);
    this.despachos
      .solicitar(
        {
          clienteId: this.esCliente ? null : this.clienteId(),
          unidades: this.items().map((i) => ({ unidadId: i.unidad.id, bultos: i.bultos })),
          documentoRef: this.ref().trim() || null,
        },
        this.claveIdempotencia,
      )
      .subscribe({
        next: (d) => this.router.navigate(['/despachos', d.id]),
        error: (e) => {
          this.enviando.set(false);
          this.error.set(mensajeError(e));
        },
      });
  }
}
