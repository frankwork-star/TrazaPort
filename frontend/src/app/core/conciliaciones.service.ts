import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../environments/environment';
import { Pagina } from './models';

export type EstadoConciliacion = 'CONFORME' | 'PENDIENTE' | 'INVESTIGANDO' | 'AJUSTADA';
export const ESTADOS_CONCILIACION: EstadoConciliacion[] = ['PENDIENTE', 'INVESTIGANDO', 'AJUSTADA', 'CONFORME'];

export interface Conciliacion {
  id: string;
  unidadId: string;
  unidadCodigo: string;
  descripcion: string;
  bultosSistema: number;
  bultosFisicos: number;
  diferencia: number;
  estado: EstadoConciliacion;
  motivo: string | null;
  contadoPor: string;
  aprobadoPor: string | null;
  fechaHora: string;
  aprobadaEn: string | null;
}

/** Con diferencia respecto al sistema el motivo es obligatorio (RN-15). */
export function motivoRequerido(bultosSistema: number, bultosFisicos: number | null): boolean {
  return bultosFisicos !== null && bultosFisicos !== bultosSistema;
}

/** El conteo es válido con al menos 1 bulto y, si hay diferencia, con motivo. */
export function conteoValido(bultosSistema: number, bultosFisicos: number | null, motivo: string): boolean {
  if (bultosFisicos === null || !Number.isInteger(bultosFisicos) || bultosFisicos < 1) return false;
  return !motivoRequerido(bultosSistema, bultosFisicos) || motivo.trim().length > 0;
}

/** Quien contó no puede aprobar su propio ajuste (RN-15); el servidor también lo verifica. */
export function puedeAprobar(c: Conciliacion, emailActual: string | null): boolean {
  return (c.estado === 'PENDIENTE' || c.estado === 'INVESTIGANDO') && !!emailActual && c.contadoPor !== emailActual;
}

@Injectable({ providedIn: 'root' })
export class ConciliacionesService {
  private readonly http = inject(HttpClient);
  private readonly url = `${environment.apiBaseUrl}/conciliaciones`;

  listar(estado: string, page: number, size: number): Observable<Pagina<Conciliacion>> {
    let params = new HttpParams().set('page', page).set('size', size);
    if (estado) params = params.set('estado', estado);
    return this.http.get<Pagina<Conciliacion>>(this.url, { params });
  }

  contar(unidadId: string, bultosFisicos: number, motivo: string | null): Observable<Conciliacion> {
    return this.http.post<Conciliacion>(this.url, { unidadId, bultosFisicos, motivo });
  }

  investigar(id: string): Observable<Conciliacion> {
    return this.http.post<Conciliacion>(`${this.url}/${id}/investigar`, {});
  }

  ajustar(id: string): Observable<Conciliacion> {
    return this.http.post<Conciliacion>(`${this.url}/${id}/ajustar`, {});
  }
}
