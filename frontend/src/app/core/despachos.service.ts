import { HttpClient, HttpHeaders, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../environments/environment';
import { Pagina } from './models';

export interface MotivoBloqueo {
  codigo: string;
  unidad: string;
  detalle: string;
}

export interface LineaDespacho {
  unidadId: string;
  codigo: string;
  descripcion: string;
  bultosRetirados: number;
  bultosDisponibles: number;
  estadoOperativo: string;
  estadoAduanero: string;
  ubicacion: string | null;
}

export interface Despacho {
  id: string;
  numero: string;
  clienteId: string;
  clienteNombre: string | null;
  estado: 'SOLICITADO' | 'VALIDADO' | 'BLOQUEADO' | 'EJECUTADO' | 'CANCELADO';
  documentoRef: string | null;
  motivosBloqueo: MotivoBloqueo[];
  lineas: LineaDespacho[];
  patenteCamion: string | null;
  nombreConductor: string | null;
  creadoEn: string;
  validadoEn: string | null;
  ejecutadoEn: string | null;
}

export interface DespachoSolicitud {
  clienteId: string | null;
  unidades: { unidadId: string; bultos: number }[];
  documentoRef: string | null;
}

export interface EjecucionSolicitud {
  patente: string;
  conductor: string;
  rutConductor: string | null;
  codigos: string[];
}

/** Título legible de cada regla de bloqueo. */
export const TITULO_MOTIVO: Record<string, string> = {
  RN_DESPACHO_CLIENTE: 'Cliente distinto',
  RN_DESPACHO_ESTADO: 'Estado de la unidad',
  RN_DESPACHO_RETENIDA: 'Retenida o en zona no apta',
  RN_DESPACHO_SIN_AUTORIZACION: 'Sin autorización de retiro',
  RN_DESPACHO_CANTIDAD: 'Cantidad excedida',
};

/** Acción sugerida para corregir cada motivo. */
export const ACCION_MOTIVO: Record<string, string> = {
  RN_DESPACHO_CLIENTE: 'Quita la unidad o corrige el cliente del despacho.',
  RN_DESPACHO_ESTADO: 'Espera a que la unidad vuelva a estar almacenada o quítala del despacho.',
  RN_DESPACHO_RETENIDA: 'Debe liberarse la retención o moverse fuera de la zona antes de despachar.',
  RN_DESPACHO_SIN_AUTORIZACION: 'El documental registra la autorización y un jefe distinto la confirma.',
  RN_DESPACHO_CANTIDAD: 'Cancela y vuelve a solicitar con una cantidad menor o igual a la disponible.',
};

@Injectable({ providedIn: 'root' })
export class DespachosService {
  private readonly http = inject(HttpClient);
  private readonly url = `${environment.apiBaseUrl}/despachos`;

  listar(estado: string, page: number, size: number): Observable<Pagina<Despacho>> {
    const params = new HttpParams().set('estado', estado).set('page', page).set('size', size);
    return this.http.get<Pagina<Despacho>>(this.url, { params });
  }

  obtener(id: string): Observable<Despacho> {
    return this.http.get<Despacho>(`${this.url}/${id}`);
  }

  solicitar(s: DespachoSolicitud, claveIdempotencia: string): Observable<Despacho> {
    return this.http.post<Despacho>(this.url, s, { headers: new HttpHeaders({ 'Idempotency-Key': claveIdempotencia }) });
  }

  validar(id: string): Observable<Despacho> {
    return this.http.post<Despacho>(`${this.url}/${id}/validar`, {});
  }

  ejecutar(id: string, s: EjecucionSolicitud): Observable<Despacho> {
    return this.http.post<Despacho>(`${this.url}/${id}/ejecutar`, s);
  }

  cancelar(id: string): Observable<Despacho> {
    return this.http.post<Despacho>(`${this.url}/${id}/cancelar`, {});
  }
}
