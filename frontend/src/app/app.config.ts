import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { ApplicationConfig, inject, provideAppInitializer, provideBrowserGlobalErrorListeners } from '@angular/core';
import { provideRouter } from '@angular/router';
import { routes } from './app.routes';
import { authInterceptor } from './core/auth.interceptor';
import { AuthStore } from './core/auth.store';
import { errorInterceptor } from './core/error.interceptor';

export const appConfig: ApplicationConfig = {
  providers: [
    provideBrowserGlobalErrorListeners(),
    provideRouter(routes),
    // Orden: auth (renueva el token y reintenta) envuelve a error (avisos globales).
    provideHttpClient(withInterceptors([authInterceptor, errorInterceptor])),
    // Recupera la sesión con la cookie de refresh antes de resolver las rutas.
    provideAppInitializer(() => inject(AuthStore).restaurar()),
  ],
};
