import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../environments/environment';
import { Contenedor, Documento, DocumentoDetalle, Pagina } from './models';

export interface DocumentoSolicitud {
  numero: string;
  tipo: string;
  documentoPadreId: string | null;
  clienteId: string;
  agenteId: string | null;
  manifiesto: string | null;
  naviera: string | null;
  naveViaje: string | null;
  tipoOperacion: string;
  bultosDeclarados: number;
  pesoDeclaradoKg: number;
  volumenDeclaradoM3: number | null;
  valorCifUsd: number | null;
  fechaArriboEstimada: string | null;
}

export interface HouseSolicitud {
  numero: string;
  clienteId: string;
  bultosDeclarados: number;
  pesoDeclaradoKg: number;
  volumenDeclaradoM3: number | null;
  valorCifUsd: number | null;
}

export interface ConsolidadoSolicitud {
  master: DocumentoSolicitud;
  houses: HouseSolicitud[];
}

export interface ContenedorSolicitud {
  numero: string;
  tipoTamano: string | null;
  documentoId: string;
  sello: string | null;
}

@Injectable({ providedIn: 'root' })
export class DocumentosService {
  private readonly http = inject(HttpClient);
  private readonly url = `${environment.apiBaseUrl}/documentos`;

  listar(q: string, tipo: string, estadoAduanero: string, page: number, size: number): Observable<Pagina<Documento>> {
    const params = new HttpParams()
      .set('q', q)
      .set('tipo', tipo)
      .set('estadoAduanero', estadoAduanero)
      .set('page', page)
      .set('size', size);
    return this.http.get<Pagina<Documento>>(this.url, { params });
  }

  obtener(id: string): Observable<DocumentoDetalle> {
    return this.http.get<DocumentoDetalle>(`${this.url}/${id}`);
  }

  crearConsolidado(s: ConsolidadoSolicitud): Observable<DocumentoDetalle> {
    return this.http.post<DocumentoDetalle>(`${this.url}/consolidado`, s);
  }

  registrarAutorizacion(id: string, ref: string, fecha: string): Observable<Documento> {
    return this.http.post<Documento>(`${this.url}/${id}/autorizacion`, { ref, fecha });
  }

  confirmarAutorizacion(id: string): Observable<Documento> {
    return this.http.post<Documento>(`${this.url}/${id}/autorizacion/confirmar`, {});
  }
}

@Injectable({ providedIn: 'root' })
export class ContenedoresService {
  private readonly http = inject(HttpClient);
  private readonly url = `${environment.apiBaseUrl}/contenedores`;

  listar(q: string, estado: string, page: number, size: number): Observable<Pagina<Contenedor>> {
    const params = new HttpParams().set('q', q).set('estado', estado).set('page', page).set('size', size);
    return this.http.get<Pagina<Contenedor>>(this.url, { params });
  }

  crear(s: ContenedorSolicitud): Observable<Contenedor> {
    return this.http.post<Contenedor>(this.url, s);
  }

  actualizar(id: string, s: ContenedorSolicitud): Observable<Contenedor> {
    return this.http.put<Contenedor>(`${this.url}/${id}`, s);
  }
}
