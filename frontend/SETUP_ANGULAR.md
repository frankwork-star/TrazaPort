# Esqueleto de Angular (T-004)

La carpeta `frontend/` se genera con el CLI de Angular (no se escribe a mano).
Desde la raíz del repositorio:

```bash
cd frontend
# Genera el proyecto en la carpeta actual (conserva proxy.conf.json y vercel.json)
npx @angular/cli@latest new trazaport-web --directory . --style=scss --routing --ssr=false --skip-git
ng add @angular/material
ng generate environments
```

> Si `ng new` se queja de que la carpeta no está vacía, genera el proyecto en otra carpeta
> y copia el contenido dentro de `frontend/`, o muévelo y vuelve a poner `proxy.conf.json` y `vercel.json`.

## 1. Conectar el proxy de desarrollo
En `angular.json`, dentro de `projects → trazaport-web → architect → serve → options`, agrega:

```json
"proxyConfig": "proxy.conf.json"
```

## 2. Environment
`src/environments/environment.ts` (y el de producción, con el mismo valor: ruta relativa, sin secretos):

```ts
export const environment = {
  production: false,
  apiBaseUrl: '/api/v1',
};
```

## 3. Servicio y pantalla de prueba
`src/app/core/health.service.ts`:

```ts
import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { environment } from '../../environments/environment';

@Injectable({ providedIn: 'root' })
export class HealthService {
  private readonly http = inject(HttpClient);
  estado() {
    return this.http.get<{ estado: string }>(`${environment.apiBaseUrl}/health`);
  }
}
```

En `src/app/app.config.ts`, agrega `provideHttpClient()` a `providers`.

En el componente raíz (`app.ts` en versiones recientes; revisa el nombre que generó el CLI):

```ts
import { Component, inject, signal } from '@angular/core';
import { HealthService } from './core/health.service';

@Component({
  selector: 'app-root',
  template: `<h1>TrazaPort</h1><p>API: {{ estado() }}</p>`,
})
export class App {
  private readonly health = inject(HealthService);
  readonly estado = signal('consultando…');
  constructor() {
    this.health.estado().subscribe({
      next: (r) => this.estado.set(r.estado),
      error: () => this.estado.set('sin respuesta'),
    });
  }
}
```

## 4. Criterio de aceptación
`ng serve` con el backend arriba muestra **API: ok**.

## 5. Vercel (T-006)
- Root Directory: `frontend`
- Output Directory: `dist/trazaport-web/browser` [verificar según tu `angular.json`]
- Edita `vercel.json` y reemplaza `TU-API.onrender.com` por la URL real de Render.
