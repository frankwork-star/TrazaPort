import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { environment } from '../../environments/environment';
import { formatearCelda, INFORMES, rangoValido, ReportesService } from './reportes.service';

describe('utilidades de informes', () => {
  it('formatea celdas nulas y booleanas', () => {
    expect(formatearCelda(null)).toBe('');
    expect(formatearCelda(undefined)).toBe('');
    expect(formatearCelda(true)).toBe('Sí');
    expect(formatearCelda(false)).toBe('No');
    expect(formatearCelda(12)).toBe('12');
  });

  it('valida el rango de fechas', () => {
    expect(rangoValido('', '')).toBe(true);
    expect(rangoValido('2026-01-01', '')).toBe(true);
    expect(rangoValido('2026-01-01', '2026-01-31')).toBe(true);
    expect(rangoValido('2026-02-01', '2026-01-31')).toBe(false);
  });

  it('define los cuatro informes con columnas', () => {
    expect(INFORMES.map((i) => i.id)).toEqual(['faltantes-sobrantes', 'subastables', 'recepcionadas', 'no-entregadas']);
    expect(INFORMES.every((i) => i.columnas.length > 0)).toBe(true);
  });
});

describe('ReportesService', () => {
  it('consulta en JSON con el rango y descarga el CSV con Accept text/csv', () => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    const http = TestBed.inject(HttpTestingController);
    const s = TestBed.inject(ReportesService);

    s.consultar('subastables', '2026-01-01', '2026-01-31').subscribe();
    const j = http.expectOne((r) => r.url === `${environment.apiBaseUrl}/reportes/subastables`);
    expect(j.request.params.get('desde')).toBe('2026-01-01');
    expect(j.request.params.get('hasta')).toBe('2026-01-31');
    j.flush([]);

    s.csv('no-entregadas', '', '').subscribe();
    const c = http.expectOne(`${environment.apiBaseUrl}/reportes/no-entregadas`);
    expect(c.request.headers.get('Accept')).toBe('text/csv');
    expect(c.request.responseType).toBe('blob');
    c.flush(new Blob(['x']));
  });
});
