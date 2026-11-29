import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { AuthStore } from './auth.store';

const usuario = {
  id: '1', email: 'a@b.cl', nombreCompleto: 'Ana', rol: 'ADMIN' as const,
  clienteId: null, activo: true, ultimoLogin: null,
};

describe('AuthStore', () => {
  let store: AuthStore;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    store = TestBed.inject(AuthStore);
    http = TestBed.inject(HttpTestingController);
  });

  it('guarda token y usuario solo en memoria al iniciar sesión', () => {
    store.login('a@b.cl', 'x').subscribe();
    http.expectOne('/api/v1/auth/login').flush({ accessToken: 'T1', expiresIn: 1800, usuario });
    expect(store.token).toBe('T1');
    expect(store.autenticado()).toBe(true);
    expect(store.tieneRol('ADMIN')).toBe(true);
    expect(store.tieneRol('OPERADOR')).toBe(false);
  });

  it('comparte un único refresh entre llamadas simultáneas', () => {
    store.refrescar().subscribe();
    store.refrescar().subscribe();
    http.expectOne('/api/v1/auth/refresh').flush({ accessToken: 'T2', expiresIn: 1800, usuario });
    expect(store.token).toBe('T2');
  });

  it('limpiar() borra la sesión', () => {
    store.login('a@b.cl', 'x').subscribe();
    http.expectOne('/api/v1/auth/login').flush({ accessToken: 'T1', expiresIn: 1800, usuario });
    store.limpiar();
    expect(store.token).toBeNull();
    expect(store.autenticado()).toBe(false);
  });
});
