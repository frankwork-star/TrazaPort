import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { AuthStore } from './auth.store';
import { Rol } from './models';

/** Sin roles: basta con estar autenticado. Con roles: además debe tener uno de ellos. */
export const roleGuard =
  (...roles: Rol[]): CanActivateFn =>
  () => {
    const store = inject(AuthStore);
    const router = inject(Router);
    if (!store.autenticado()) {
      return router.createUrlTree(['/login']);
    }
    return store.tieneRol(...roles) ? true : router.createUrlTree(['/']);
  };
