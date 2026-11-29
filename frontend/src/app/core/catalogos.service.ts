import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../environments/environment';
import { Cliente, Pagina, Parametro, Ubicacion } from './models';

export interface ClienteSolicitud {
  rut: string;
  razonSocial: string;
  tipo: string;
  emailContacto: string | null;
}

export interface UbicacionSolicitud {
  tipoZona: string;
  zona: string;
  fila: number;
  posicion: number;
  nivel: number;
  capacidad: number;
}

export interface GenerarSolicitud {
  tipoZona: string;
  zona: string;
  filaDesde: number;
  filaHasta: number;
  posicionDesde: number;
  posicionHasta: number;
  nivelDesde: number;
  nivelHasta: number;
  capacidad: number;
}

@Injectable({ providedIn: 'root' })
export class ClientesService {
  private readonly http = inject(HttpClient);
  private readonly url = `${environment.apiBaseUrl}/clientes`;

  listar(q: string, soloActivos: boolean, page: number, size: number): Observable<Pagina<Cliente>> {
    const params = new HttpParams().set('q', q).set('soloActivos', soloActivos).set('page', page).set('size', size);
    return this.http.get<Pagina<Cliente>>(this.url, { params });
  }
  crear(s: ClienteSolicitud): Observable<Cliente> {
    return this.http.post<Cliente>(this.url, s);
  }
  actualizar(id: string, s: ClienteSolicitud): Observable<Cliente> {
    return this.http.put<Cliente>(`${this.url}/${id}`, s);
  }
  cambiarActivo(id: string, activo: boolean): Observable<Cliente> {
    return this.http.patch<Cliente>(`${this.url}/${id}/activo`, { activo });
  }
}

@Injectable({ providedIn: 'root' })
export class UbicacionesService {
  private readonly http = inject(HttpClient);
  private readonly url = `${environment.apiBaseUrl}/ubicaciones`;

  listar(q: string, tipoZona: string, soloActivas: boolean, page: number, size: number): Observable<Pagina<Ubicacion>> {
    const params = new HttpParams()
      .set('q', q)
      .set('tipoZona', tipoZona)
      .set('soloActivas', soloActivas)
      .set('page', page)
      .set('size', size);
    return this.http.get<Pagina<Ubicacion>>(this.url, { params });
  }
  crear(s: UbicacionSolicitud): Observable<Ubicacion> {
    return this.http.post<Ubicacion>(this.url, s);
  }
  actualizar(id: string, s: UbicacionSolicitud): Observable<Ubicacion> {
    return this.http.put<Ubicacion>(`${this.url}/${id}`, s);
  }
  cambiarActiva(id: string, activa: boolean): Observable<Ubicacion> {
    return this.http.patch<Ubicacion>(`${this.url}/${id}/activa`, { activa });
  }
  generar(s: GenerarSolicitud): Observable<Ubicacion[]> {
    return this.http.post<Ubicacion[]>(`${this.url}/generar`, s);
  }
}

@Injectable({ providedIn: 'root' })
export class ParametrosService {
  private readonly http = inject(HttpClient);
  private readonly url = `${environment.apiBaseUrl}/parametros`;

  listar(): Observable<Parametro[]> {
    return this.http.get<Parametro[]>(this.url);
  }
  actualizar(clave: string, valor: string): Observable<Parametro> {
    return this.http.put<Parametro>(`${this.url}/${encodeURIComponent(clave)}`, { valor });
  }
}
