import { HttpClient } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { Observable, catchError, finalize, firstValueFrom, map, of, shareReplay, tap } from 'rxjs';
import { environment } from '../../environments/environment';
import { LoginRespuesta, Rol, Usuario } from './models';

/**
 * Estado de sesión. El access token vive SOLO en memoria (nunca en localStorage):
 * al recargar la página se recupera con la cookie HttpOnly de refresh.
 */
@Injectable({ providedIn: 'root' })
export class AuthStore {
  private readonly http = inject(HttpClient);
  private readonly base = `${environment.apiBaseUrl}/auth`;

  private readonly _token = signal<string | null>(null);
  private readonly _usuario = signal<Usuario | null>(null);
  private refrescando$: Observable<string> | null = null;

  readonly usuario = this._usuario.asReadonly();
  readonly autenticado = computed(() => this._usuario() !== null);
  readonly rol = computed<Rol | null>(() => this._usuario()?.rol ?? null);

  get token(): string | null {
    return this._token();
  }

  login(email: string, password: string): Observable<LoginRespuesta> {
    return this.http
      .post<LoginRespuesta>(`${this.base}/login`, { email, password })
      .pipe(tap((r) => this.aplicar(r)));
  }

  /** Un solo refresh en vuelo: varias peticiones 401 simultáneas comparten el mismo. */
  refrescar(): Observable<string> {
    if (!this.refrescando$) {
      this.refrescando$ = this.http.post<LoginRespuesta>(`${this.base}/refresh`, {}).pipe(
        tap((r) => this.aplicar(r)),
        map((r) => r.accessToken),
        finalize(() => (this.refrescando$ = null)),
        shareReplay({ bufferSize: 1, refCount: false }),
      );
    }
    return this.refrescando$;
  }

  /** Al arrancar la app: intenta recuperar la sesión; si no hay cookie válida, queda sin sesión. */
  async restaurar(): Promise<void> {
    await firstValueFrom(this.refrescar().pipe(catchError(() => of(null))));
  }

  logout(): Observable<unknown> {
    return this.http.post(`${this.base}/logout`, {}).pipe(
      catchError(() => of(null)),
      finalize(() => this.limpiar()),
    );
  }

  limpiar(): void {
    this._token.set(null);
    this._usuario.set(null);
  }

  tieneRol(...roles: Rol[]): boolean {
    const actual = this._usuario()?.rol;
    return !!actual && (roles.length === 0 || roles.includes(actual));
  }

  private aplicar(r: LoginRespuesta): void {
    this._token.set(r.accessToken);
    this._usuario.set(r.usuario);
  }
}
