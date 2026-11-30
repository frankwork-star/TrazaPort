# T-093 — Lista de endurecimiento (estado)

| Control | Dónde | Verificado por |
|---|---|---|
| Denegación por defecto + `@PreAuthorize` en cada endpoint | SecurityConfig / controladores | `PermisosEndpointsTest` |
| Contraseñas con BCrypt, mínimo 12 caracteres | UsuarioService | `UsuarioServiceTest` |
| Refresh token HttpOnly + SameSite=Strict, rotación | AuthService | `RefreshTokenServiceTest` |
| Límite de 10 intentos de login/min/IP (429) | RateLimitFilter | `IntegracionApiTest#demasiadosIntentos…` |
| CSP `default-src 'none'`, HSTS, nosniff, DENY, no-referrer | SecurityConfig | `IntegracionApiTest#cabeceras…` |
| CORS solo orígenes de `CORS_ALLOWED_ORIGINS` | SecurityConfig | `IntegracionApiTest#cors…` |
| Errores genéricos (sin pila ni nombres internos) | GlobalExceptionHandler, `server.error.include-*: never` | `IntegracionApiTest#cabeceras…` |
| Actuator desactivado; Swagger inexistente (404) | application.yml + SecurityConfig | `IntegracionApiTest#cabeceras…` |
| Aislamiento por cliente (404) | servicios de consulta | `IntegracionApiTest#clienteSoloVeLoSuyo…` |
| Doble control de autorización (RN-12) | DocumentoService | `IntegracionApiTest#despacho…` |
| Secretos solo por variables de entorno | trazaport.yml | revisión + `.gitignore` de `.env` |
| Dependencias vigiladas | dependabot.yml, seguridad.yml | semanal |

Pendiente de revisión manual antes de la demo: en Render `COOKIE_SECURE=true`, `CORS_ALLOWED_ORIGINS` = solo la URL de Vercel,
`JWT_SECRET` de al menos 32 caracteres aleatorios y distinto del de desarrollo.
