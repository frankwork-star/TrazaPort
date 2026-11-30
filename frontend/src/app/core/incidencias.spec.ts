import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { environment } from '../../environments/environment';
import { exigeDiferencia, IncidenciasService, resolucionValida } from './incidencias.service';
import { coherente, InspeccionesService, resultadoSugerido } from './inspecciones.service';

describe('reglas de incidencias', () => {
  it('solo faltante y sobrante exigen diferencia', () => {
    expect(exigeDiferencia('FALTANTE')).toBe(true);
    expect(exigeDiferencia('SOBRANTE')).toBe(true);
    expect(exigeDiferencia('DANO')).toBe(false);
    expect(exigeDiferencia('SELLO')).toBe(false);
  });

  it('la resolución necesita al menos 10 caracteres reales', () => {
    expect(resolucionValida('')).toBe(false);
    expect(resolucionValida('   corto   ')).toBe(false);
    expect(resolucionValida('Se repuso el sello')).toBe(true);
  });
});

describe('reglas de inspecciones', () => {
  it('retención y liberación determinan el resultado', () => {
    expect(resultadoSugerido('RETENCION')).toBe('RETENIDO');
    expect(resultadoSugerido('LIBERACION')).toBe('LIBERADO');
    expect(resultadoSugerido('AFORO')).toBeNull();
  });

  it('detecta combinaciones incoherentes', () => {
    expect(coherente('RETENCION', 'RETENIDO')).toBe(true);
    expect(coherente('RETENCION', 'CONFORME')).toBe(false);
    expect(coherente('LIBERACION', 'RETENIDO')).toBe(false);
    expect(coherente('AFORO', 'OBSERVADO')).toBe(true);
  });
});

describe('servicios HTTP', () => {
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    http = TestBed.inject(HttpTestingController);
  });

  it('IncidenciasService.listar envía solo los filtros con valor', () => {
    TestBed.inject(IncidenciasService).listar('ABIERTA', '', 0, 20).subscribe();
    const req = http.expectOne((r) => r.url === `${environment.apiBaseUrl}/incidencias`);
    expect(req.request.params.get('estado')).toBe('ABIERTA');
    expect(req.request.params.has('tipo')).toBe(false);
    req.flush({ content: [], page: 0, size: 20, totalElements: 0 });
  });

  it('IncidenciasService.cerrar manda la resolución', () => {
    TestBed.inject(IncidenciasService).cerrar('i1', 'Se repuso el sello').subscribe();
    const req = http.expectOne(`${environment.apiBaseUrl}/incidencias/i1/cerrar`);
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual({ resolucion: 'Se repuso el sello' });
    req.flush({});
  });

  it('InspeccionesService.registrar apunta a la unidad', () => {
    TestBed.inject(InspeccionesService)
      .registrar('u1', { organismo: 'SAG', tipo: 'AFORO', resultado: 'CONFORME', documentoRef: null, observaciones: null })
      .subscribe();
    const req = http.expectOne(`${environment.apiBaseUrl}/unidades/u1/inspecciones`);
    expect(req.request.method).toBe('POST');
    req.flush({});
  });
});
