import { Component, inject, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { mensajeError } from '../../core/errores';
import {
  ImportacionService, motivoArchivoInvalido, PLANTILLA_CSV, ResultadoImportacion, resumen,
} from '../../core/importacion.service';

@Component({
  selector: 'app-importacion',
  imports: [MatButtonModule],
  template: `
    <section class="pagina">
      <h1>Importar manifiesto (CSV)</h1>
      <p class="nota">
        Cada fila es un documento. Las filas válidas se importan aunque otras fallen, y las que fallan se listan con su
        número de fila y el motivo. Pon los MASTER antes de sus HOUSE. El archivo debe estar en UTF-8 y no superar 1 MB
        ni 1.000 filas.
      </p>
      <ul class="nota">
        <li>Columnas obligatorias: numero, tipo (MASTER o HOUSE), rutCliente, tipoOperacion (IMPORTACION o EXPORTACION), bultos, pesoKg.</li>
        <li>Opcionales: numeroPadre (obligatoria en un HOUSE), manifiesto, naviera, naveViaje, volumenM3, valorCifUsd, fechaArribo (AAAA-MM-DD o DD-MM-AAAA).</li>
        <li>Decimales con coma o punto. Separador «;» o «,».</li>
      </ul>

      <div class="acciones">
        <button mat-stroked-button type="button" (click)="descargarPlantilla()">Descargar plantilla</button>
        <label class="archivo">
          <span class="etiqueta">Archivo CSV</span>
          <input type="file" accept=".csv,text/csv" (change)="elegir($event)" />
        </label>
        <button mat-flat-button type="button" [disabled]="!archivo() || enviando()" (click)="subir()">Importar</button>
      </div>
      @if (aviso()) { <p class="error" role="alert">{{ aviso() }}</p> }

      @if (resultado(); as r) {
        <p [class.ok]="r.errores.length === 0" [class.error]="r.errores.length > 0" role="status">{{ texto(r) }}</p>
        @if (r.errores.length > 0) {
          <div class="contenedor-tabla">
            <table class="tabla">
              <thead><tr><th scope="col">Fila</th><th scope="col">Documento</th><th scope="col">Campo</th><th scope="col">Motivo</th></tr></thead>
              <tbody>
                @for (e of r.errores; track e.fila) {
                  <tr><td>{{ e.fila }}</td><td>{{ e.numero }}</td><td>{{ e.campo ?? '—' }}</td><td>{{ e.mensaje }}</td></tr>
                }
              </tbody>
            </table>
          </div>
          <p class="nota">Corrige solo las filas con error y vuelve a subir un archivo con ellas: las ya importadas no se duplican (el número de BL es único).</p>
        }
      }
    </section>
  `,
  styles: `
    .pagina { padding: 24px; } .acciones { display: flex; flex-wrap: wrap; gap: 12px; align-items: center; margin: 16px 0; }
    .archivo { display: flex; flex-direction: column; font-size: .9em; } .etiqueta { opacity: .75; }
    .contenedor-tabla { overflow-x: auto; } .tabla { border-collapse: collapse; width: 100%; }
    .tabla th, .tabla td { border-bottom: 1px solid #c8c8c8; padding: 8px 12px; text-align: left; }
    .nota { opacity: .75; } .error { color: #b3261e; } .ok { color: #1b6e2d; }
    @media (max-width: 720px) { .pagina { padding: 12px; } }
  `,
})
export class Importacion {
  private readonly api = inject(ImportacionService);
  protected readonly archivo = signal<File | null>(null);
  protected readonly enviando = signal(false);
  protected readonly aviso = signal<string | null>(null);
  protected readonly resultado = signal<ResultadoImportacion | null>(null);
  protected readonly texto = resumen;

  protected elegir(evento: Event): void {
    const f = (evento.target as HTMLInputElement).files?.[0] ?? null;
    this.resultado.set(null);
    const motivo = f ? motivoArchivoInvalido(f.name, f.size) : null;
    this.aviso.set(motivo);
    this.archivo.set(f && !motivo ? f : null);
  }

  protected subir(): void {
    const f = this.archivo();
    if (!f) return;
    this.enviando.set(true);
    this.aviso.set(null);
    this.api.importar(f).subscribe({
      next: (r) => {
        this.enviando.set(false);
        this.resultado.set(r);
      },
      error: (e) => {
        this.enviando.set(false);
        this.aviso.set(mensajeError(e));
      },
    });
  }

  protected descargarPlantilla(): void {
    const url = URL.createObjectURL(new Blob([PLANTILLA_CSV], { type: 'text/csv;charset=utf-8' }));
    const a = document.createElement('a');
    a.href = url;
    a.download = 'plantilla-manifiesto.csv';
    a.click();
    URL.revokeObjectURL(url);
  }
}
