import { HttpErrorResponse } from '@angular/common/http';

/** Extrae un mensaje legible de una respuesta Problem Details del backend. */
export function mensajeError(err: unknown): string {
  if (err instanceof HttpErrorResponse) {
    if (err.status === 0) {
      return 'No hay conexión con el servidor. Si es el primer acceso, puede estar despertando: reintenta en unos segundos.';
    }
    const detalle = err.error?.detail;
    if (typeof detalle === 'string' && detalle.length > 0) {
      return detalle;
    }
    if (err.status === 403) return 'No tienes permiso para esta acción.';
    if (err.status === 401) return 'Tu sesión expiró. Inicia sesión nuevamente.';
    if (err.status >= 500) return 'Error interno del servidor. Intenta nuevamente.';
  }
  return 'Ocurrió un error inesperado.';
}

export function codigoError(err: unknown): string | null {
  return err instanceof HttpErrorResponse ? (err.error?.codigo ?? null) : null;
}
