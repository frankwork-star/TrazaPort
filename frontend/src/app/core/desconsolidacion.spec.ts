import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { environment } from '../../environments/environment';
import { DesconsolidacionService, resumenDesconsolidacion } from './desconsolidacion.service';

const base = { contenedorId: 'c1', numero: 'DEMU1234560', estado: 'DESCONSOLIDADO', bultosDeclarados: 10, unidades: 3, incidenciaId: null };

describe('resumenDesconsolidacion', () => {
  it('sin diferencia no menciona incidencias', () => {
    const t = resumenDesconsolidacion({ ...base, bultosRecibidos: 10, diferencia: 0 });
    expect(t).toContain('desconsolidado');
    expect(t).not.toContain('incidencia');
  });

  it('con faltante informa los bultos', () => {
    const t = resumenDesconsolidacion({ ...base, bultosRecibidos: 8, diferencia: -2, incidenciaId: 'i1' });
    expect(t).toContain('faltante de 2 bultos');
  });

  it('con sobrante informa los bultos', () => {
    const t = resumenDesconsolidacion({ ...base, bultosRecibidos: 13, diferencia: 3, incidenciaId: 'i1' });
    expect(t).toContain('sobrante de 3 bultos');
  });
});

describe('DesconsolidacionService', () => {
  it('envía la confirmación de diferencia al contenedor indicado', () => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    const http = TestBed.inject(HttpTestingController);
    TestBed.inject(DesconsolidacionService).desconsolidar('c1', true, 'ok').subscribe();
    const req = http.expectOne(`${environment.apiBaseUrl}/contenedores/c1/desconsolidar`);
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual({ confirmarDiferencia: true, observaciones: 'ok' });
    req.flush({});
  });
});
