import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { environment } from '../../environments/environment';
import { IngresosService, LARGO_MAXIMO_BUSQUEDA, limpiarBusqueda, textoEstadoIngreso } from './ingresos.service';

describe('utilidades de ingresos', () => {
  it('limpia y acota el texto de búsqueda', () => {
    expect(limpiarBusqueda('  mbl-001 ')).toBe('mbl-001');
    expect(limpiarBusqueda('x'.repeat(100)).length).toBe(LARGO_MAXIMO_BUSQUEDA);
    expect(limpiarBusqueda('   ')).toBe('');
  });

  it('da un texto para cada estado', () => {
    expect(textoEstadoIngreso('ESPERADO')).toBe('Esperado');
    expect(textoEstadoIngreso('ATRASADO')).toBe('Atrasado');
    expect(textoEstadoIngreso('RECIBIDO')).toBe('Ya recibido');
  });
});

describe('IngresosService', () => {
  it('envía q solo si hay texto', () => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    const http = TestBed.inject(HttpTestingController);
    const s = TestBed.inject(IngresosService);

    s.buscar(' abcd12 ').subscribe();
    const a = http.expectOne((r) => r.url === `${environment.apiBaseUrl}/ingresos-esperados`);
    expect(a.request.params.get('q')).toBe('abcd12');
    a.flush([]);

    s.buscar('  ').subscribe();
    const b = http.expectOne((r) => r.url === `${environment.apiBaseUrl}/ingresos-esperados`);
    expect(b.request.params.has('q')).toBe(false);
    b.flush([]);
  });
});
