import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { environment } from '../../environments/environment';
import { Conciliacion, ConciliacionesService, conteoValido, motivoRequerido, puedeAprobar } from './conciliaciones.service';

const base: Conciliacion = {
  id: 'c1', unidadId: 'u1', unidadCodigo: 'X', descripcion: 'd', bultosSistema: 10, bultosFisicos: 8, diferencia: -2,
  estado: 'PENDIENTE', motivo: 'm', contadoPor: 'inv@demo.cl', aprobadoPor: null, fechaHora: '2026-01-01T00:00:00Z',
  aprobadaEn: null,
};

describe('reglas de conciliación', () => {
  it('exige motivo solo cuando el conteo difiere del sistema', () => {
    expect(motivoRequerido(10, 10)).toBe(false);
    expect(motivoRequerido(10, 8)).toBe(true);
    expect(motivoRequerido(10, null)).toBe(false);
  });

  it('valida el conteo', () => {
    expect(conteoValido(10, 10, '')).toBe(true);
    expect(conteoValido(10, 8, '')).toBe(false);
    expect(conteoValido(10, 8, 'Dañados')).toBe(true);
    expect(conteoValido(10, 0, 'x')).toBe(false);
    expect(conteoValido(10, null, 'x')).toBe(false);
  });

  it('quien contó no puede aprobar', () => {
    expect(puedeAprobar(base, 'inv@demo.cl')).toBe(false);
    expect(puedeAprobar(base, 'jefe@demo.cl')).toBe(true);
    expect(puedeAprobar({ ...base, estado: 'AJUSTADA' }, 'jefe@demo.cl')).toBe(false);
    expect(puedeAprobar(base, null)).toBe(false);
  });
});

describe('ConciliacionesService', () => {
  it('registra el conteo y aprueba el ajuste en las rutas esperadas', () => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    const http = TestBed.inject(HttpTestingController);
    const s = TestBed.inject(ConciliacionesService);

    s.contar('u1', 8, 'Dañados').subscribe();
    const c = http.expectOne(`${environment.apiBaseUrl}/conciliaciones`);
    expect(c.request.method).toBe('POST');
    expect(c.request.body).toEqual({ unidadId: 'u1', bultosFisicos: 8, motivo: 'Dañados' });
    c.flush(base);

    s.ajustar('c1').subscribe();
    const a = http.expectOne(`${environment.apiBaseUrl}/conciliaciones/c1/ajustar`);
    expect(a.request.method).toBe('POST');
    a.flush(base);
  });
});
