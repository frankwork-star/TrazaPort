import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../environments/environment';

export type EstadoIngreso = 'ESPERADO' | 'ATRASADO' | 'RECIBIDO';

export interface IngresoEsperado {
  documentoId: string;
  numero: string;
  tipoOperacion: string;
  cliente: string;
  fechaArriboEstimada: string | null;
  estadoAduanero: string;
  naviera: string | null;
  naveViaje: string | null;
  contenedores: string | null;
  recepciones: number;
  ultimaPatente: string | null;
  estadoIngreso: EstadoIngreso;
}

const TEXTO_ESTADO: Record<EstadoIngreso, string> = {
  ESPERADO: 'Esperado',
  ATRASADO: 'Atrasado',
  RECIBIDO: 'Ya recibido',
};

/** Texto del estado (el significado no depende solo del color). */
export function textoEstadoIngreso(e: EstadoIngreso): string {
  return TEXTO_ESTADO[e] ?? e;
}

/** Máximo de caracteres de búsqueda que acepta el servidor. */
export const LARGO_MAXIMO_BUSQUEDA = 40;

/** Quita espacios sobrantes; «» si no hay nada que buscar. */
export function limpiarBusqueda(texto: string): string {
  return texto.trim().slice(0, LARGO_MAXIMO_BUSQUEDA);
}

@Injectable({ providedIn: 'root' })
export class IngresosService {
  private readonly http = inject(HttpClient);

  buscar(q: string): Observable<IngresoEsperado[]> {
    let params = new HttpParams();
    const texto = limpiarBusqueda(q);
    if (texto) params = params.set('q', texto);
    return this.http.get<IngresoEsperado[]>(`${environment.apiBaseUrl}/ingresos-esperados`, { params });
  }
}
