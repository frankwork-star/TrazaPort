import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../environments/environment';

export interface Desconsolidacion {
  contenedorId: string;
  numero: string;
  estado: string;
  bultosDeclarados: number;
  bultosRecibidos: number;
  diferencia: number;
  incidenciaId: string | null;
  unidades: number;
}

/** Código que devuelve el servidor cuando los bultos recibidos no coinciden con los declarados (RN-09). */
export const CODIGO_DIFERENCIA = 'RN_DESCONSOLIDACION_SUMA';

/** Texto del resultado, con la diferencia si la hubo. */
export function resumenDesconsolidacion(r: Desconsolidacion): string {
  const base = `Contenedor ${r.numero} desconsolidado (${r.unidades} unidades).`;
  if (r.diferencia === 0) return base;
  const tipo = r.diferencia < 0 ? 'faltante' : 'sobrante';
  return `${base} Se abrió una incidencia de ${tipo} de ${Math.abs(r.diferencia)} bultos.`;
}

@Injectable({ providedIn: 'root' })
export class DesconsolidacionService {
  private readonly http = inject(HttpClient);

  desconsolidar(id: string, confirmarDiferencia: boolean, observaciones: string | null): Observable<Desconsolidacion> {
    return this.http.post<Desconsolidacion>(`${environment.apiBaseUrl}/contenedores/${id}/desconsolidar`, {
      confirmarDiferencia,
      observaciones,
    });
  }
}
