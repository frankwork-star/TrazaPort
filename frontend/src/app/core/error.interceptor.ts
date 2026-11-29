import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { MatSnackBar } from '@angular/material/snack-bar';
import { catchError, throwError } from 'rxjs';
import { mensajeError } from './errores';

/**
 * Avisos globales para fallos que ninguna pantalla maneja por sí sola:
 * sin conexión, 403 y errores del servidor. Los 4xx de formulario los muestra cada pantalla.
 */
export const errorInterceptor: HttpInterceptorFn = (req, next) => {
  const aviso = inject(MatSnackBar);
  return next(req).pipe(
    catchError((err: unknown) => {
      if (err instanceof HttpErrorResponse && !req.url.includes('/auth/refresh')) {
        if (err.status === 0 || err.status === 403 || err.status >= 500) {
          aviso.open(mensajeError(err), 'Cerrar', { duration: 6000 });
        }
      }
      return throwError(() => err);
    }),
  );
};
