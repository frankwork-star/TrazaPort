import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../environments/environment';
import { Pagina } from './models';

export interface Unidad {
  id: string;
  codigo: string;
  codigoExterno: string | null;
  tipo: string;
  descripcion: string;
  bultos: number;
  pesoKg: number;
  documentoId: string | null;
  documentoNumero: string | null;
  clienteId: string | null;
  clienteNombre: string | null;
  ubicacionId: string | null;
  ubicacionCodigo: string | null;
  estadoFisico: string;
  estadoAduanero: string;
  estadoOperativo: string;
  fechaRecepcion: string;
  fechaLimiteDeposito: string;
  diasEnDeposito: number;
  nivelAlerta: number;
  vencida: boolean;
  version: number;
}

export interface EventoUnidad {
  id: number;
  tipoEvento: string;
  ubicacionOrigen: string | null;
  ubicacionDestino: string | null;
  usuario: string | null;
  equipo: string | null;
  documentoRef: string | null;
  observaciones: string | null;
  origen: string;
  fechaHoraEvento: string;
  fechaHoraRegistro: string;
}

export interface FiltrosUnidades {
  codigo: string;
  estadoOperativo: string;
  estadoAduanero: string;
  clienteId?: string;
}

export interface MovimientoSolicitud {
  unidadId: string;
  ubicacionDestinoId: string;
  version: number;
  equipo: string | null;
  observaciones: string | null;
}

/** Texto corto de la alerta de permanencia (el significado no depende solo del color). */
export function textoAlerta(u: Pick<Unidad, 'vencida' | 'nivelAlerta' | 'diasEnDeposito'>): string {
  if (u.vencida) return 'Plazo vencido';
  return u.nivelAlerta > 0 ? `Día ${u.diasEnDeposito} (alerta ${u.nivelAlerta})` : '';
}

@Injectable({ providedIn: 'root' })
export class InventarioService {
  private readonly http = inject(HttpClient);
  private readonly url = `${environment.apiBaseUrl}/unidades`;

  buscar(f: FiltrosUnidades, page: number, size: number): Observable<Pagina<Unidad>> {
    let params = new HttpParams()
      .set('codigo', f.codigo)
      .set('estadoOperativo', f.estadoOperativo)
      .set('estadoAduanero', f.estadoAduanero)
      .set('page', page)
      .set('size', size);
    if (f.clienteId) params = params.set('clienteId', f.clienteId);
    return this.http.get<Pagina<Unidad>>(this.url, { params });
  }

  porCodigo(codigo: string): Observable<Unidad> {
    return this.http.get<Unidad>(`${this.url}/por-codigo/${encodeURIComponent(codigo)}`);
  }

  obtener(id: string): Observable<Unidad> {
    return this.http.get<Unidad>(`${this.url}/${id}`);
  }

  historial(id: string): Observable<EventoUnidad[]> {
    return this.http.get<EventoUnidad[]>(`${this.url}/${id}/historial`);
  }

  mover(s: MovimientoSolicitud): Observable<Unidad> {
    return this.http.post<Unidad>(`${environment.apiBaseUrl}/movimientos`, s);
  }

  permanencia(): Observable<Unidad[]> {
    return this.http.get<Unidad[]>(`${environment.apiBaseUrl}/reportes/permanencia`);
  }
}
