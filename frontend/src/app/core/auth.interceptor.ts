import { HttpErrorResponse, HttpInterceptorFn, HttpRequest } from '@angular/common/http';
import { inject } from '@angular/core';
import { Router } from '@angular/router';
import { catchError, switchMap, throwError } from 'rxjs';
import { environment } from '../../environments/environment';
import { AuthStore } from './auth.store';

const RUTAS_AUTH = ['/auth/login', '/auth/refresh', '/auth/logout'];

function conToken<T>(req: HttpRequest<T>, token: string | null): HttpRequest<T> {
  return token ? req.clone({ setHeaders: { Authorization: `Bearer ${token}` } }) : req;
}

/**
 * Agrega el Bearer a las llamadas a la API. Ante un 401 intenta UN refresh y reintenta
 * UNA vez la petición original; si el refresh falla, cierra la sesión y va al login.
 */
export const authInterceptor: HttpInterceptorFn = (req, next) => {
  const store = inject(AuthStore);
  const router = inject(Router);

  const esApi = req.url.startsWith(environment.apiBaseUrl);
  const esAuth = RUTAS_AUTH.some((r) => req.url.includes(r));
  if (!esApi || esAuth) {
    return next(req);
  }

  return next(conToken(req, store.token)).pipe(
    catchError((err: unknown) => {
      if (err instanceof HttpErrorResponse && err.status === 401) {
        return store.refrescar().pipe(
          switchMap((token) => next(conToken(req, token))),
          catchError((e: unknown) => {
            store.limpiar();
            void router.navigate(['/login']);
            return throwError(() => e);
          }),
        );
      }
      return throwError(() => err);
    }),
  );
};
