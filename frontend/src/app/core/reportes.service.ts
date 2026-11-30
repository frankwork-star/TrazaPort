import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../environments/environment';

export type InformeId = 'faltantes-sobrantes' | 'subastables' | 'recepcionadas' | 'no-entregadas';

export interface ColumnaInforme {
  campo: string;
  titulo: string;
}

export interface DefinicionInforme {
  id: InformeId;
  titulo: string;
  descripcion: string;
  columnas: ColumnaInforme[];
}

export const INFORMES: DefinicionInforme[] = [
  {
    id: 'faltantes-sobrantes',
    titulo: 'Faltantes y sobrantes por manifiesto',
    descripcion: 'Bultos y kilos faltantes y sobrantes registrados en incidencias, agrupados por manifiesto y documento.',
    columnas: [
      { campo: 'manifiesto', titulo: 'Manifiesto' },
      { campo: 'documento', titulo: 'Documento' },
      { campo: 'cliente', titulo: 'Cliente' },
      { campo: 'bultosFaltantes', titulo: 'Bultos faltantes' },
      { campo: 'bultosSobrantes', titulo: 'Bultos sobrantes' },
      { campo: 'kilosFaltantes', titulo: 'Kilos faltantes' },
      { campo: 'kilosSobrantes', titulo: 'Kilos sobrantes' },
      { campo: 'incidencias', titulo: 'Incidencias' },
    ],
  },
  {
    id: 'subastables',
    titulo: 'Mercancías subastables',
    descripcion: 'Unidades aún en el recinto cuyo plazo de depósito (o su prórroga) ya venció. El rango filtra la fecha límite.',
    columnas: [
      { campo: 'codigo', titulo: 'Código' },
      { campo: 'descripcion', titulo: 'Descripción' },
      { campo: 'cliente', titulo: 'Cliente' },
      { campo: 'documento', titulo: 'Documento' },
      { campo: 'bultos', titulo: 'Bultos' },
      { campo: 'fechaLimite', titulo: 'Fecha límite' },
      { campo: 'diasVencida', titulo: 'Días vencida' },
      { campo: 'ubicacion', titulo: 'Ubicación' },
    ],
  },
  {
    id: 'recepcionadas',
    titulo: 'Mercancías recepcionadas',
    descripcion: 'Todo lo recibido en el rango de fechas, indicando si ya fue entregado.',
    columnas: [
      { campo: 'codigo', titulo: 'Código' },
      { campo: 'descripcion', titulo: 'Descripción' },
      { campo: 'cliente', titulo: 'Cliente' },
      { campo: 'documento', titulo: 'Documento' },
      { campo: 'bultos', titulo: 'Bultos' },
      { campo: 'fechaRecepcion', titulo: 'Recepción' },
      { campo: 'estadoOperativo', titulo: 'Estado' },
      { campo: 'entregada', titulo: 'Entregada' },
    ],
  },
  {
    id: 'no-entregadas',
    titulo: 'Recepcionadas y no entregadas',
    descripcion: 'Lo recibido en el rango que sigue en el recinto (no despachado).',
    columnas: [
      { campo: 'codigo', titulo: 'Código' },
      { campo: 'descripcion', titulo: 'Descripción' },
      { campo: 'cliente', titulo: 'Cliente' },
      { campo: 'documento', titulo: 'Documento' },
      { campo: 'bultos', titulo: 'Bultos' },
      { campo: 'fechaRecepcion', titulo: 'Recepción' },
      { campo: 'estadoOperativo', titulo: 'Estado' },
    ],
  },
];

/** Texto de una celda: vacío para nulos, «Sí/No» para booleanos. */
export function formatearCelda(valor: unknown): string {
  if (valor === null || valor === undefined) return '';
  if (typeof valor === 'boolean') return valor ? 'Sí' : 'No';
  return String(valor);
}

/** El rango es válido si alguno está vacío o «desde» no es posterior a «hasta». */
export function rangoValido(desde: string, hasta: string): boolean {
  return !desde || !hasta || desde <= hasta;
}

@Injectable({ providedIn: 'root' })
export class ReportesService {
  private readonly http = inject(HttpClient);

  private params(desde: string, hasta: string): HttpParams {
    let p = new HttpParams();
    if (desde) p = p.set('desde', desde);
    if (hasta) p = p.set('hasta', hasta);
    return p;
  }

  consultar(id: InformeId, desde: string, hasta: string): Observable<Record<string, unknown>[]> {
    return this.http.get<Record<string, unknown>[]>(`${environment.apiBaseUrl}/reportes/${id}`, {
      params: this.params(desde, hasta),
    });
  }

  /** Pide el CSV con Accept: text/csv y lo devuelve como Blob para descargarlo. */
  csv(id: InformeId, desde: string, hasta: string): Observable<Blob> {
    return this.http.get(`${environment.apiBaseUrl}/reportes/${id}`, {
      params: this.params(desde, hasta),
      headers: { Accept: 'text/csv' },
      responseType: 'blob',
    });
  }
}
