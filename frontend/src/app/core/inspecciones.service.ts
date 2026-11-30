import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../environments/environment';
import { Pagina } from './models';

export type Organismo = 'ADUANAS' | 'SAG' | 'SALUD' | 'OTRO';
export type TipoInspeccion = 'AFORO' | 'INSPECCION' | 'RETENCION' | 'LIBERACION';
export type ResultadoInspeccion = 'CONFORME' | 'OBSERVADO' | 'RETENIDO' | 'LIBERADO';

export const ORGANISMOS: Organismo[] = ['ADUANAS', 'SAG', 'SALUD', 'OTRO'];
export const TIPOS_INSPECCION: TipoInspeccion[] = ['AFORO', 'INSPECCION', 'RETENCION', 'LIBERACION'];
export const RESULTADOS: ResultadoInspeccion[] = ['CONFORME', 'OBSERVADO', 'RETENIDO', 'LIBERADO'];

export interface Inspeccion {
  id: string;
  unidadId: string;
  unidadCodigo: string;
  organismo: Organismo;
  tipo: TipoInspeccion;
  resultado: ResultadoInspeccion;
  documentoRef: string | null;
  observaciones: string | null;
  fechaHora: string;
  registradoPor: string;
}

export interface InspeccionSolicitud {
  organismo: Organismo;
  tipo: TipoInspeccion;
  resultado: ResultadoInspeccion;
  documentoRef: string | null;
  observaciones: string | null;
}

/** Resultado que corresponde a un tipo que lo determina (retención ↔ retenido, liberación ↔ liberado). */
export function resultadoSugerido(tipo: TipoInspeccion): ResultadoInspeccion | null {
  if (tipo === 'RETENCION') return 'RETENIDO';
  if (tipo === 'LIBERACION') return 'LIBERADO';
  return null;
}

/** Misma regla de coherencia que el servidor (RN_INSPECCION_RESULTADO). */
export function coherente(tipo: TipoInspeccion, resultado: ResultadoInspeccion): boolean {
  const esperado = resultadoSugerido(tipo);
  return esperado === null || esperado === resultado;
}

@Injectable({ providedIn: 'root' })
export class InspeccionesService {
  private readonly http = inject(HttpClient);

  listar(resultado: string, page: number, size: number): Observable<Pagina<Inspeccion>> {
    let params = new HttpParams().set('page', page).set('size', size);
    if (resultado) params = params.set('resultado', resultado);
    return this.http.get<Pagina<Inspeccion>>(`${environment.apiBaseUrl}/inspecciones`, { params });
  }

  registrar(unidadId: string, s: InspeccionSolicitud): Observable<Inspeccion> {
    return this.http.post<Inspeccion>(`${environment.apiBaseUrl}/unidades/${unidadId}/inspecciones`, s);
  }
}
