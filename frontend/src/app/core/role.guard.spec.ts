import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Router, UrlTree, provideRouter } from '@angular/router';
import { AuthStore } from './auth.store';
import { roleGuard } from './role.guard';

const usuario = (rol: string) => ({
  id: '1', email: 'a@b.cl', nombreCompleto: 'Ana', rol, clienteId: null, activo: true, ultimoLogin: null,
});

describe('roleGuard', () => {
  let store: AuthStore;
  let router: Router;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])] });
    store = TestBed.inject(AuthStore);
    router = TestBed.inject(Router);
  });

  const ejecutar = (...roles: any[]) =>
    TestBed.runInInjectionContext(() => roleGuard(...roles)({} as any, {} as any)) as boolean | UrlTree;

  const iniciarSesion = (rol: string) => {
    // Las señales privadas se llenan a través de login(); aquí se simula con el mismo método público.
    (store as any)._usuario.set(usuario(rol));
  };

  it('sin sesión redirige a /login', () => {
    const r = ejecutar();
    expect(r instanceof UrlTree).toBe(true);
    expect(router.serializeUrl(r as UrlTree)).toBe('/login');
  });

  it('con sesión y sin roles exigidos deja pasar', () => {
    iniciarSesion('OPERADOR');
    expect(ejecutar()).toBe(true);
  });

  it('con el rol exigido deja pasar', () => {
    iniciarSesion('JEFE_OPERACIONES');
    expect(ejecutar('JEFE_OPERACIONES', 'ADMIN')).toBe(true);
  });

  it('sin el rol exigido redirige al inicio', () => {
    iniciarSesion('PORTERIA');
    const r = ejecutar('ADMIN');
    expect(r instanceof UrlTree).toBe(true);
    expect(router.serializeUrl(r as UrlTree)).toBe('/');
  });
});
