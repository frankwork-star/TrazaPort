import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { environment } from '../../environments/environment';
import { ComprobanteVersion, ComprobantesService, hayCambios, reemplazoValido, vigente } from './comprobantes.service';

const v1: ComprobanteVersion = {
  id: 'c1', recepcionId: 'r1', numero: 'CR-000007', version: 1, tipoPeso: 'DOCUMENTAL', pesoKg: 400, bultos: 4,
  refAutorizacionAduana: null, motivo: null, anulado: false, reemplazaA: null, fechaEmision: '2026-06-01T10:00:00Z',
};

describe('reglas de reemplazo de comprobante', () => {
  it('detecta si hay cambios', () => {
    expect(hayCambios(v1, 'DOCUMENTAL', 400, 4)).toBe(false);
    expect(hayCambios(v1, 'VERIFICADO', 400, 4)).toBe(true);
    expect(hayCambios(v1, 'DOCUMENTAL', 395.5, 4)).toBe(true);
    expect(hayCambios(v1, 'DOCUMENTAL', 400, 3)).toBe(true);
  });

  it('exige referencia, motivo y algún cambio', () => {
    expect(reemplazoValido(v1, 'ADU-1', 'Pesaje', 'VERIFICADO', 395.5, 4)).toBe(true);
    expect(reemplazoValido(v1, '  ', 'Pesaje', 'VERIFICADO', 395.5, 4)).toBe(false);
    expect(reemplazoValido(v1, 'ADU-1', '', 'VERIFICADO', 395.5, 4)).toBe(false);
    expect(reemplazoValido(v1, 'ADU-1', 'Pesaje', 'DOCUMENTAL', 400, 4)).toBe(false);
    expect(reemplazoValido(v1, 'ADU-1', 'Pesaje', 'VERIFICADO', null, 4)).toBe(false);
    expect(reemplazoValido(v1, 'ADU-1', 'Pesaje', 'VERIFICADO', 395.5, -1)).toBe(false);
    expect(reemplazoValido(v1, 'ADU-1', 'Pesaje', 'VERIFICADO', 395.5, 2.5)).toBe(false);
    expect(reemplazoValido(v1, 'x'.repeat(61), 'Pesaje', 'VERIFICADO', 395.5, 4)).toBe(false);
    expect(reemplazoValido(v1, 'ADU-1', 'm'.repeat(201), 'VERIFICADO', 395.5, 4)).toBe(false);
  });

  it('la versión vigente es la no anulada', () => {
    const v2: ComprobanteVersion = { ...v1, id: 'c2', version: 2 };
    expect(vigente([v2, { ...v1, anulado: true }])?.id).toBe('c2');
    expect(vigente([{ ...v1, anulado: true }])).toBeNull();
  });
});

describe('ComprobantesService', () => {
  it('pide el historial y envía el reemplazo', () => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    const http = TestBed.inject(HttpTestingController);
    const s = TestBed.inject(ComprobantesService);

    s.versiones('r1').subscribe();
    http.expectOne(`${environment.apiBaseUrl}/recepciones/r1/comprobantes`).flush([]);

    const cuerpo = { refAutorizacionAduana: 'ADU-1', motivo: 'Pesaje', tipoPeso: 'VERIFICADO' as const, pesoKg: 395.5, bultos: 4 };
    s.reemplazar('c1', cuerpo).subscribe();
    const req = http.expectOne(`${environment.apiBaseUrl}/comprobantes/c1/reemplazo`);
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual(cuerpo);
    req.flush(v1);
  });
});
