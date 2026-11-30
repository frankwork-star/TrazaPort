import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { environment } from '../../environments/environment';
import { AuthStore } from './auth.store';
import { authInterceptor } from './auth.interceptor';

const usuario = {
  id: '1', email: 'a@b.cl', nombreCompleto: 'Ana', rol: 'ADMIN' as const,
  clienteId: null, activo: true, ultimoLogin: null,
};

describe('authInterceptor', () => {
  let http: HttpClient;
  let ctrl: HttpTestingController;
  let store: AuthStore;
  const api = `${environment.apiBaseUrl}/clientes`;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(withInterceptors([authInterceptor])), provideHttpClientTesting(), provideRouter([])],
    });
    http = TestBed.inject(HttpClient);
    ctrl = TestBed.inject(HttpTestingController);
    store = TestBed.inject(AuthStore);
    store.login('a@b.cl', 'x').subscribe();
    ctrl.expectOne(`${environment.apiBaseUrl}/auth/login`).flush({ accessToken: 'T1', expiresIn: 1800, usuario });
  });

  it('agrega el Bearer a las llamadas a la API', () => {
    http.get(api).subscribe();
    const req = ctrl.expectOne(api);
    expect(req.request.headers.get('Authorization')).toBe('Bearer T1');
    req.flush([]);
  });

  it('no agrega el Bearer a llamadas externas', () => {
    http.get('https://ejemplo.cl/x').subscribe();
    const req = ctrl.expectOne('https://ejemplo.cl/x');
    expect(req.request.headers.has('Authorization')).toBe(false);
    req.flush({});
  });

  it('ante un 401 refresca una vez y reintenta con el token nuevo', () => {
    let resultado: unknown;
    http.get(api).subscribe((r) => (resultado = r));
    ctrl.expectOne(api).flush({}, { status: 401, statusText: 'Unauthorized' });
    ctrl.expectOne(`${environment.apiBaseUrl}/auth/refresh`)
      .flush({ accessToken: 'T2', expiresIn: 1800, usuario });
    const reintento = ctrl.expectOne(api);
    expect(reintento.request.headers.get('Authorization')).toBe('Bearer T2');
    reintento.flush({ ok: true });
    expect(resultado).toEqual({ ok: true });
  });

  it('si el refresh falla cierra la sesión y va al login', () => {
    const router = TestBed.inject(Router);
    let destino: unknown = null;
    (router as any).navigate = (cmd: unknown) => {
      destino = cmd;
      return Promise.resolve(true);
    };
    http.get(api).subscribe({ error: () => undefined });
    ctrl.expectOne(api).flush({}, { status: 401, statusText: 'Unauthorized' });
    ctrl.expectOne(`${environment.apiBaseUrl}/auth/refresh`).flush({}, { status: 401, statusText: 'Unauthorized' });
    expect(store.autenticado()).toBe(false);
    expect(destino).toEqual(['/login']);
  });
});
