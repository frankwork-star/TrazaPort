import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../environments/environment';

export interface ComprobanteVersion {
  id: string;
  recepcionId: string;
  numero: string;
  version: number;
  tipoPeso: 'VERIFICADO' | 'DOCUMENTAL';
  pesoKg: number;
  bultos: number;
  refAutorizacionAduana: string | null;
  motivo: string | null;
  anulado: boolean;
  reemplazaA: string | null;
  fechaEmision: string;
}

export interface ReemplazoSolicitud {
  refAutorizacionAduana: string;
  motivo: string;
  tipoPeso: 'VERIFICADO' | 'DOCUMENTAL';
  pesoKg: number;
  bultos: number;
}

export const MAX_REFERENCIA = 60;
export const MAX_MOTIVO = 200;

/** El reemplazo debe cambiar al menos el tipo de peso, el peso o los bultos (si no, no hay nada que corregir). */
export function hayCambios(actual: ComprobanteVersion, tipoPeso: string, pesoKg: number | null, bultos: number | null): boolean {
  return actual.tipoPeso !== tipoPeso || Number(actual.pesoKg) !== Number(pesoKg) || actual.bultos !== bultos;
}

/** Validación de la pantalla, igual a la del servidor (RN-19). */
export function reemplazoValido(
  actual: ComprobanteVersion, ref: string, motivo: string, tipoPeso: string, pesoKg: number | null, bultos: number | null,
): boolean {
  if (!ref.trim() || ref.trim().length > MAX_REFERENCIA) return false;
  if (!motivo.trim() || motivo.trim().length > MAX_MOTIVO) return false;
  if (pesoKg === null || !(pesoKg >= 0)) return false;
  if (bultos === null || !Number.isInteger(bultos) || bultos < 0) return false;
  return hayCambios(actual, tipoPeso, pesoKg, bultos);
}

/** La versión vigente es la que no está anulada. */
export function vigente(versiones: ComprobanteVersion[]): ComprobanteVersion | null {
  return versiones.find((v) => !v.anulado) ?? null;
}

@Injectable({ providedIn: 'root' })
export class ComprobantesService {
  private readonly http = inject(HttpClient);

  versiones(recepcionId: string): Observable<ComprobanteVersion[]> {
    return this.http.get<ComprobanteVersion[]>(`${environment.apiBaseUrl}/recepciones/${recepcionId}/comprobantes`);
  }

  reemplazar(comprobanteId: string, s: ReemplazoSolicitud): Observable<ComprobanteVersion> {
    return this.http.post<ComprobanteVersion>(`${environment.apiBaseUrl}/comprobantes/${comprobanteId}/reemplazo`, s);
  }
}
