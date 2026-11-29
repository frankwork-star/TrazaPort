import { HttpClient, HttpHeaders, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../environments/environment';
import { Pagina } from './models';

export interface UnidadSolicitud {
  descripcion: string;
  tipo: 'PALLET' | 'CAJA' | 'BULTO';
  bultos: number;
  pesoKg: number;
  volumenM3: number | null;
  estadoFisico: 'SIN_DANOS' | 'DANADO';
  codigoExterno: string | null;
}

export interface RecepcionSolicitud {
  documentoId: string;
  contenedorId: string | null;
  patenteCamion: string;
  nombreConductor: string;
  rutConductor: string | null;
  selloRecibido: string | null;
  pesoRecibidoKg: number;
  tipoPeso: 'VERIFICADO' | 'DOCUMENTAL';
  bultosRecibidos: number;
  observaciones: string | null;
  fechaHoraEvento: string | null;
  unidades: UnidadSolicitud[];
}

export interface RecepcionResumen {
  id: string;
  comprobante: string;
  documentoNumero: string;
  patenteCamion: string;
  bultosRecibidos: number;
  pesoRecibidoKg: number;
  estado: string;
  origen: string;
  fechaHoraEvento: string;
}

export interface ComprobanteDto {
  id: string;
  numero: string;
  version: number;
  tipoPeso: string;
  pesoKg: number;
  bultos: number;
  refAutorizacionAduana: string | null;
  anulado: boolean;
  fechaEmision: string;
}

export interface UnidadRecibida {
  id: string;
  codigo: string;
  tipo: string;
  descripcion: string;
  bultos: number;
  pesoKg: number;
  estadoFisico: string;
  estadoAduanero: string;
  estadoOperativo: string;
  documentoId: string | null;
  fechaLimiteDeposito: string;
}

export interface IncidenciaDto {
  id: string;
  tipo: string;
  bultosDiferencia: number | null;
  kilosDiferencia: number | null;
  descripcion: string;
  estado: string;
  unidadId: string | null;
}

export interface RecepcionDetalle {
  id: string;
  documentoId: string | null;
  documentoNumero: string | null;
  contenedorId: string | null;
  contenedorNumero: string | null;
  patenteCamion: string;
  nombreConductor: string;
  rutConductor: string | null;
  selloRecibido: string | null;
  pesoRecibidoKg: number;
  tipoPeso: string;
  bultosRecibidos: number;
  observaciones: string | null;
  estado: string;
  origen: string;
  fechaHoraEvento: string;
  fechaHoraRegistro: string;
  comprobante: ComprobanteDto | null;
  unidades: UnidadRecibida[];
  incidencias: IncidenciaDto[];
}

@Injectable({ providedIn: 'root' })
export class RecepcionesService {
  private readonly http = inject(HttpClient);
  private readonly url = `${environment.apiBaseUrl}/recepciones`;

  listar(desde: string, hasta: string, page: number, size: number): Observable<Pagina<RecepcionResumen>> {
    let params = new HttpParams().set('page', page).set('size', size);
    if (desde) params = params.set('desde', desde);
    if (hasta) params = params.set('hasta', hasta);
    return this.http.get<Pagina<RecepcionResumen>>(this.url, { params });
  }

  obtener(id: string): Observable<RecepcionDetalle> {
    return this.http.get<RecepcionDetalle>(`${this.url}/${id}`);
  }

  /** La clave de idempotencia evita duplicar la recepción si se reintenta la misma confirmación. */
  crear(s: RecepcionSolicitud, claveIdempotencia: string): Observable<RecepcionDetalle> {
    return this.http.post<RecepcionDetalle>(this.url, s, {
      headers: new HttpHeaders({ 'Idempotency-Key': claveIdempotencia }),
    });
  }

  aclararSobrante(recepcionId: string, unidadId: string, documentoId: string): Observable<RecepcionDetalle> {
    return this.http.post<RecepcionDetalle>(`${this.url}/${recepcionId}/sobrantes/${unidadId}/aclarar`, {
      documentoId,
    });
  }
}
