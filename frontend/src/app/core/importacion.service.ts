import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../environments/environment';

export interface ErrorFilaImportacion {
  fila: number;
  numero: string;
  campo: string | null;
  codigo: string;
  mensaje: string;
}

export interface ResultadoImportacion {
  filasTotal: number;
  filasOk: number;
  errores: ErrorFilaImportacion[];
}

export const TAMANO_MAXIMO_BYTES = 1_000_000;

/** Plantilla descargable: MASTER primero y sus HOUSE después. */
export const PLANTILLA_CSV =
  '﻿numero;tipo;numeroPadre;rutCliente;tipoOperacion;bultos;pesoKg;manifiesto;naviera;naveViaje;volumenM3;valorCifUsd;fechaArribo\r\n' +
  'MBL-EJEMPLO-001;MASTER;;76123456-0;IMPORTACION;4;400,00;MAN-001;Naviera Sur;Nave 123;;;30-11-2026\r\n' +
  'HBL-EJEMPLO-001;HOUSE;MBL-EJEMPLO-001;76123456-0;IMPORTACION;2;200,00;MAN-001;Naviera Sur;Nave 123;;;30-11-2026\r\n';

/** Valida el archivo antes de subirlo; devuelve el motivo o null si sirve. */
export function motivoArchivoInvalido(nombre: string, tamano: number): string | null {
  if (!/\.csv$/i.test(nombre)) return 'El archivo debe ser .csv (en Excel: Guardar como «CSV UTF-8»).';
  if (tamano === 0) return 'El archivo está vacío.';
  if (tamano > TAMANO_MAXIMO_BYTES) return 'El archivo supera 1 MB.';
  return null;
}

/** Texto del resultado para la persona. */
export function resumen(r: ResultadoImportacion): string {
  if (r.filasTotal === 0) return 'El archivo no tenía filas con datos.';
  if (r.errores.length === 0) return `Se importaron las ${r.filasOk} filas.`;
  return `Se importaron ${r.filasOk} de ${r.filasTotal} filas; ${r.errores.length} con error (las demás quedaron guardadas).`;
}

@Injectable({ providedIn: 'root' })
export class ImportacionService {
  private readonly http = inject(HttpClient);

  importar(archivo: File): Observable<ResultadoImportacion> {
    const datos = new FormData();
    datos.append('archivo', archivo);
    return this.http.post<ResultadoImportacion>(`${environment.apiBaseUrl}/documentos/importar`, datos);
  }
}
