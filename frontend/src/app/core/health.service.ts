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