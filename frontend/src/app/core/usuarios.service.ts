import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../environments/environment';
import { AuditoriaRegistro, Pagina, Rol, Usuario } from './models';

export interface UsuarioCrear {
  email: string;
  nombreCompleto: string;
  rol: Rol;
  clienteId: string | null;
  password: string;
}

export interface UsuarioActualizar {
  nombreCompleto: string;
  rol: Rol;
  clienteId: string | null;
}

export interface FiltroAuditoria {
  entidad?: string;
  accion?: string;
  desde?: string;
  hasta?: string;
  page: number;
  size: number;
}

@Injectable({ providedIn: 'root' })
export class UsuariosService {
  private readonly http = inject(HttpClient);
  private readonly url = `${environment.apiBaseUrl}/usuarios`;

  listar(page: number, size: number): Observable<Pagina<Usuario>> {
    const params = new HttpParams().set('page', page).set('size', size);
    return this.http.get<Pagina<Usuario>>(this.url, { params });
  }

  crear(s: UsuarioCrear): Observable<Usuario> {
    return this.http.post<Usuario>(this.url, s);
  }

  actualizar(id: string, s: UsuarioActualizar): Observable<Usuario> {
    return this.http.put<Usuario>(`${this.url}/${id}`, s);
  }

  cambiarActivo(id: string, activo: boolean): Observable<Usuario> {
    return this.http.patch<Usuario>(`${this.url}/${id}/activo`, { activo });
  }

  restablecerPassword(id: string, password: string): Observable<void> {
    return this.http.post<void>(`${this.url}/${id}/password`, { password });
  }
}

@Injectable({ providedIn: 'root' })
export class AuditoriaService {
  private readonly http = inject(HttpClient);
  private readonly url = `${environment.apiBaseUrl}/auditoria`;

  listar(f: FiltroAuditoria): Observable<Pagina<AuditoriaRegistro>> {
    let params = new HttpParams().set('page', f.page).set('size', f.size);
    for (const campo of ['entidad', 'accion', 'desde', 'hasta'] as const) {
      const valor = f[campo];
      if (valor) params = params.set(campo, valor);
    }
    return this.http.get<Pagina<AuditoriaRegistro>>(this.url, { params });
  }
}
