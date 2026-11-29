import { TestBed } from '@angular/core/testing';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideHttpClient } from '@angular/common/http';
import { RecepcionesService } from './recepciones.service';

describe('RecepcionesService', () => {
  it('envía la clave de idempotencia en el encabezado', () => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    const http = TestBed.inject(HttpTestingController);
    TestBed.inject(RecepcionesService).crear({} as never, 'clave-123').subscribe();
    const req = http.expectOne((r) => r.url.endsWith('/recepciones'));
    expect(req.request.method).toBe('POST');
    expect(req.request.headers.get('Idempotency-Key')).toBe('clave-123');
    req.flush({});
  });
});
