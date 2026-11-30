import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../environments/environment';
import { Pagina } from './models';

export type TipoIncidencia = 'DANO' | 'FALTANTE' | 'SOBRANTE' | 'SELLO' | 'OTRA';
export type EstadoIncidencia = 'ABIERTA' | 'EN_INVESTIGACION' | 'RESUELTA';

export const TIPOS_INCIDENCIA: TipoIncidencia[] = ['DANO', 'FALTANTE', 'SOBRANTE', 'SELLO', 'OTRA'];
export const ESTADOS_INCIDENCIA: EstadoIncidencia[] = ['ABIERTA', 'EN_INVESTIGACION', 'RESUELTA'];

export interface Incidencia {
  id: string;
  tipo: TipoIncidencia;
  estado: EstadoIncidencia;
  descripcion: string;
  bultosDiferencia: number | null;
  kilosDiferencia: number | null;
  unidadId: string | null;
  unidadCodigo: string | null;
  recepcionId: string | null;
  documentoId: string | null;
  documentoNumero: string | null;
  detectadaPor: string;
  creadoEn: string;
  resolucion: string | null;
  cerradaEn: string | null;
}

export interface IncidenciaSolicitud {
  tipo: TipoIncidencia;
  descripcion: string;
  unidadId: string | null;
  recepcionId: string | null;
  documentoId: string | null;
  bultosDiferencia: number | null;
  kilosDiferencia: number | null;
}

/** Un faltante o sobrante debe indicar la diferencia; el resto no la necesita. */
export function exigeDiferencia(tipo: string): boolean {
  return tipo === 'FALTANTE' || tipo === 'SOBRANTE';
}

/** La resolución es obligatoria para cerrar (mínimo 10 caracteres, como en el servidor). */
export function resolucionValida(texto: string): boolean {
  return texto.trim().length >= 10;
}

@Injectable({ providedIn: 'root' })
export class IncidenciasService {
  private readonly http = inject(HttpClient);
  private readonly url = `${environment.apiBaseUrl}/incidencias`;

  listar(estado: string, tipo: string, page: number, size: number): Observable<Pagina<Incidencia>> {
    let params = new HttpParams().set('page', page).set('size', size);
    if (estado) params = params.set('estado', estado);
    if (tipo) params = params.set('tipo', tipo);
    return this.http.get<Pagina<Incidencia>>(this.url, { params });
  }

  crear(s: IncidenciaSolicitud): Observable<Incidencia> {
    return this.http.post<Incidencia>(this.url, s);
  }

  investigar(id: string): Observable<Incidencia> {
    return this.http.patch<Incidencia>(`${this.url}/${id}/estado`, { estado: 'EN_INVESTIGACION' });
  }

  cerrar(id: string, resolucion: string): Observable<Incidencia> {
    return this.http.post<Incidencia>(`${this.url}/${id}/cerrar`, { resolucion });
  }
}
