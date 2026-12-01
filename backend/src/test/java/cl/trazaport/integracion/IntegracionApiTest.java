package cl.trazaport.integracion;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.junit.jupiter.api.condition.EnabledIf;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.testcontainers.DockerClientFactory;

/**
 * T-091: pruebas de integración contra un PostgreSQL real (Testcontainers) con la aplicación completa:
 * seguridad, Flyway, JPA y reglas de negocio. Se omiten solas si no hay Docker.
 *
 * Las pruebas son SECUENCIALES y comparten datos (un flujo de punta a punta): no las reordenes.
 * Ojo: el limitador de login permite 10 intentos por minuto por IP; la clase usa 8 y deja el
 * de limitación para el final.
 */
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
            "spring.datasource.url=jdbc:tc:postgresql:16-alpine:///trazaport?TC_DAEMON=true",
            "spring.datasource.username=test",
            "spring.datasource.password=test",
            "spring.flyway.url=jdbc:tc:postgresql:16-alpine:///trazaport?TC_DAEMON=true",
            "spring.flyway.user=test",
            "spring.flyway.password=test",
            "spring.datasource.driver-class-name=org.testcontainers.jdbc.ContainerDatabaseDriver",
            "trazaport.jwt.secret=clave-de-pruebas-de-integracion-0123456789-abcdef",
            "trazaport.cookie-secure=false",
            "trazaport.cors-allowed-origins=http://localhost:4200",
            "trazaport.admin-bootstrap.email=admin@prueba.cl",
            "trazaport.admin-bootstrap.password=ClaveAdmin-2026x"
        })
@EnabledIf("dockerDisponible")
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class IntegracionApiTest {

    static boolean dockerDisponible() {
        try {
            return DockerClientFactory.instance().isDockerAvailable();
        } catch (Throwable e) {
            return false;
        }
    }

    private static final String PASS = "ClaveSegura-2026x";

    @LocalServerPort
    int puerto;

    private final HttpClient cliente = HttpClient.newHttpClient();

    // Estado compartido entre pruebas (flujo de punta a punta).
    private static final Map<String, String> tokens = new HashMap<>();
    private static String clienteA;
    private static String clienteB;
    private static String ubicacion1;
    private static String ubicacion2;
    private static String houseId;
    private static String unidadId;
    private static String unidadCodigo;
    private static String despachoId;

    // ------------------------------------------------------------------ utilidades HTTP

    record Resp(int status, String body, java.net.http.HttpHeaders headers) {
        String str(String path) {
            return JsonPath.read(body, path).toString();
        }
        int tam(String path) {
            return ((List<?>) JsonPath.read(body, path)).size();
        }
    }

    Resp http(String metodo, String ruta, String token, String json, String... cabeceras) throws Exception {
        var b = HttpRequest.newBuilder(URI.create("http://localhost:" + puerto + ruta))
                .header("Content-Type", "application/json");
        if (token != null) {
            b.header("Authorization", "Bearer " + token);
        }
        for (int i = 0; i + 1 < cabeceras.length; i += 2) {
            b.header(cabeceras[i], cabeceras[i + 1]);
        }
        b.method(metodo, json == null ? BodyPublishers.noBody() : BodyPublishers.ofString(json));
        HttpResponse<String> r = cliente.send(b.build(), BodyHandlers.ofString());
        return new Resp(r.statusCode(), r.body(), r.headers());
    }

    Resp get(String ruta, String token) throws Exception {
        return http("GET", ruta, token, null);
    }

    Resp post(String ruta, String token, String json, String... cabeceras) throws Exception {
        return http("POST", ruta, token, json, cabeceras);
    }

    String login(String email, String password) throws Exception {
        Resp r = post("/api/v1/auth/login", null, "{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}");
        assertThat(r.status()).as("login de %s: %s", email, r.body()).isEqualTo(200);
        return r.str("$.accessToken");
    }

    static String rut(int cuerpo) {
        String c = String.valueOf(cuerpo);
        int suma = 0;
        int factor = 2;
        for (int i = c.length() - 1; i >= 0; i--) {
            suma += (c.charAt(i) - '0') * factor;
            factor = factor == 7 ? 2 : factor + 1;
        }
        int r = 11 - (suma % 11);
        return c + "-" + (r == 11 ? "0" : r == 10 ? "K" : String.valueOf(r));
    }

    void crearUsuario(String email, String rol, String clienteId) throws Exception {
        String cli = clienteId == null ? "null" : "\"" + clienteId + "\"";
        Resp r = post("/api/v1/usuarios", tokens.get("ADMIN"),
                "{\"email\":\"" + email + "\",\"nombreCompleto\":\"Prueba " + rol + "\",\"rol\":\"" + rol
                        + "\",\"clienteId\":" + cli + ",\"password\":\"" + PASS + "\"}");
        assertThat(r.status()).as("crear usuario %s: %s", rol, r.body()).isEqualTo(201);
    }

    String crearCliente(String rutCuerpo, String nombre) throws Exception {
        Resp r = post("/api/v1/clientes", tokens.get("JEFE"),
                "{\"rut\":\"" + rut(Integer.parseInt(rutCuerpo)) + "\",\"razonSocial\":\"" + nombre
                        + "\",\"tipo\":\"IMPORTADOR\",\"emailContacto\":null}");
        assertThat(r.status()).as("crear cliente: %s", r.body()).isEqualTo(201);
        return r.str("$.id");
    }

    String ubicacion(String zona, int posicion) throws Exception {
        Resp r = post("/api/v1/ubicaciones", tokens.get("JEFE"),
                "{\"tipoZona\":\"NORMAL\",\"zona\":\"" + zona + "\",\"fila\":1,\"posicion\":" + posicion
                        + ",\"nivel\":1,\"capacidad\":50}");
        assertThat(r.status()).as("crear ubicación: %s", r.body()).isEqualTo(201);
        return r.str("$.id");
    }

    String recepcionJson(String documentoId, int bultos) {
        return "{\"documentoId\":\"" + documentoId + "\",\"patenteCamion\":\"ABCD12\",\"nombreConductor\":\"Juan Pérez\","
                + "\"pesoRecibidoKg\":" + (bultos * 100) + ",\"tipoPeso\":\"DOCUMENTAL\",\"bultosRecibidos\":" + bultos
                + ",\"unidades\":[{\"descripcion\":\"Pallet de prueba\",\"tipo\":\"PALLET\",\"bultos\":" + bultos
                + ",\"pesoKg\":" + (bultos * 100) + ",\"estadoFisico\":\"SIN_DANOS\"}]}";
    }

    // ------------------------------------------------------------------ 1. autenticación y preparación

    @Test
    @Order(1)
    void loginCorrectoYIncorrecto() throws Exception {
        tokens.put("ADMIN", login("admin@prueba.cl", "ClaveAdmin-2026x"));

        Resp mal = post("/api/v1/auth/login", null, "{\"email\":\"admin@prueba.cl\",\"password\":\"incorrecta-123\"}");
        assertThat(mal.status()).isEqualTo(401);
        // El mensaje no debe revelar si el correo existe.
        Resp noExiste = post("/api/v1/auth/login", null, "{\"email\":\"nadie@prueba.cl\",\"password\":\"incorrecta-123\"}");
        assertThat(noExiste.status()).isEqualTo(401);
        assertThat(noExiste.str("$.detail")).isEqualTo(mal.str("$.detail"));
    }

    @Test
    @Order(2)
    void preparaUsuariosYMaestros() throws Exception {
        crearUsuario("jefe@prueba.cl", "JEFE_OPERACIONES", null);
        crearUsuario("doc@prueba.cl", "ENCARGADO_DOCUMENTAL", null);
        crearUsuario("op@prueba.cl", "OPERADOR", null);
        tokens.put("JEFE", login("jefe@prueba.cl", PASS));
        tokens.put("DOC", login("doc@prueba.cl", PASS));
        tokens.put("OP", login("op@prueba.cl", PASS));

        clienteA = crearCliente("76123456", "Importadora A");
        clienteB = crearCliente("77654321", "Importadora B");
        crearUsuario("cliente.a@prueba.cl", "CLIENTE", clienteA);
        crearUsuario("cliente.b@prueba.cl", "CLIENTE", clienteB);
        tokens.put("CLIENTE_A", login("cliente.a@prueba.cl", PASS));
        tokens.put("CLIENTE_B", login("cliente.b@prueba.cl", PASS));

        ubicacion1 = ubicacion("A", 1);
        ubicacion2 = ubicacion("A", 2);
    }

    // ------------------------------------------------------------------ 2. recepción con idempotencia

    @Test
    @Order(3)
    void recepcionIdempotenteCreaUnaSolaRecepcion() throws Exception {
        String consolidado = "{\"master\":{\"numero\":\"MBL-INT-001\",\"tipo\":\"MASTER\",\"documentoPadreId\":null,"
                + "\"clienteId\":\"" + clienteA + "\",\"tipoOperacion\":\"IMPORTACION\",\"bultosDeclarados\":10,"
                + "\"pesoDeclaradoKg\":1000},\"houses\":[{\"numero\":\"HBL-INT-001\",\"clienteId\":\"" + clienteA
                + "\",\"bultosDeclarados\":10,\"pesoDeclaradoKg\":1000}]}";
        Resp doc = post("/api/v1/documentos/consolidado", tokens.get("DOC"), consolidado);
        assertThat(doc.status()).as(doc.body()).isEqualTo(201);
        houseId = doc.str("$.hijos[0].id");

        String clave = UUID.randomUUID().toString();
        Resp r1 = post("/api/v1/recepciones", tokens.get("OP"), recepcionJson(houseId, 10), "Idempotency-Key", clave);
        assertThat(r1.status()).as(r1.body()).isIn(200, 201);
        Resp r2 = post("/api/v1/recepciones", tokens.get("OP"), recepcionJson(houseId, 10), "Idempotency-Key", clave);
        assertThat(r2.status()).as(r2.body()).isIn(200, 201);
        assertThat(r2.str("$.id")).isEqualTo(r1.str("$.id"));
        assertThat(r2.str("$.comprobante.numero")).isEqualTo(r1.str("$.comprobante.numero"));

        unidadId = r1.str("$.unidades[0].id");
        unidadCodigo = r1.str("$.unidades[0].codigo");

        Resp lista = get("/api/v1/recepciones?documentoId=" + houseId, tokens.get("OP"));
        assertThat(lista.status()).isEqualTo(200);
        assertThat(lista.str("$.totalElements")).isEqualTo("1");
    }

    // ------------------------------------------------------------------ 3. movimiento y control de versión

    @Test
    @Order(4)
    void movimientoUbicaLaUnidadYRechazaVersionVieja() throws Exception {
        Resp u = get("/api/v1/unidades/" + unidadId, tokens.get("OP"));
        assertThat(u.status()).isEqualTo(200);
        int version = Integer.parseInt(u.str("$.version"));

        String cuerpo = "{\"unidadId\":\"" + unidadId + "\",\"ubicacionDestinoId\":\"" + ubicacion1 + "\",\"version\":";
        Resp m1 = post("/api/v1/movimientos", tokens.get("OP"), cuerpo + version + "}");
        assertThat(m1.status()).as(m1.body()).isIn(200, 201);

        // Reusar la versión anterior simula a dos operadores moviendo la misma unidad a la vez.
        Resp m2 = post("/api/v1/movimientos", tokens.get("OP"),
                cuerpo.replace(ubicacion1, ubicacion2) + version + "}");
        assertThat(m2.status()).as(m2.body()).isEqualTo(409);

        Resp hist = get("/api/v1/unidades/" + unidadId + "/historial", tokens.get("OP"));
        assertThat(hist.status()).isEqualTo(200);
        assertThat(hist.body()).contains("INGRESO");
    }

    // ------------------------------------------------------------------ 4. despacho con doble control

    @Test
    @Order(5)
    void despachoSeBloqueaSinAutorizacionYSeEjecutaConDobleControl() throws Exception {
        Resp sol = post("/api/v1/despachos", tokens.get("DOC"),
                "{\"clienteId\":\"" + clienteA + "\",\"unidades\":[{\"unidadId\":\"" + unidadId + "\",\"bultos\":10}]}",
                "Idempotency-Key", UUID.randomUUID().toString());
        assertThat(sol.status()).as(sol.body()).isEqualTo(201);
        despachoId = sol.str("$.id");

        Resp bloqueado = post("/api/v1/despachos/" + despachoId + "/validar", tokens.get("DOC"), null);
        assertThat(bloqueado.status()).as(bloqueado.body()).isEqualTo(200);
        assertThat(bloqueado.str("$.estado")).isEqualTo("BLOQUEADO");
        assertThat(bloqueado.body()).contains("RN_DESPACHO_SIN_AUTORIZACION");

        // RN-12: registra DOCUMENTAL, confirma JEFE (otra persona). Un JEFE no puede registrar.
        String aut = "{\"ref\":\"AUT-INT-001\",\"fecha\":\"" + java.time.LocalDate.now().minusDays(1) + "\"}";
        assertThat(post("/api/v1/documentos/" + houseId + "/autorizacion", tokens.get("JEFE"), aut).status())
                .isEqualTo(403);
        assertThat(post("/api/v1/documentos/" + houseId + "/autorizacion", tokens.get("DOC"), aut).status())
                .isEqualTo(200);
        assertThat(post("/api/v1/documentos/" + houseId + "/autorizacion/confirmar", tokens.get("JEFE"), null).status())
                .isEqualTo(200);

        Resp ok = post("/api/v1/despachos/" + despachoId + "/validar", tokens.get("DOC"), null);
        assertThat(ok.str("$.estado")).as(ok.body()).isEqualTo("VALIDADO");

        // RN-13: un código distinto al de la unidad no sirve.
        Resp malCodigo = post("/api/v1/despachos/" + despachoId + "/ejecutar", tokens.get("OP"),
                "{\"patente\":\"WXYZ99\",\"conductor\":\"Pedro Soto\",\"codigos\":[\"AAAA-AAAB\"]}");
        assertThat(malCodigo.status()).isGreaterThanOrEqualTo(400);

        Resp ejec = post("/api/v1/despachos/" + despachoId + "/ejecutar", tokens.get("OP"),
                "{\"patente\":\"WXYZ99\",\"conductor\":\"Pedro Soto\",\"codigos\":[\"" + unidadCodigo + "\"]}");
        assertThat(ejec.status()).as(ejec.body()).isEqualTo(200);
        assertThat(ejec.str("$.estado")).isEqualTo("EJECUTADO");

        Resp unidad = get("/api/v1/unidades/" + unidadId, tokens.get("OP"));
        assertThat(unidad.str("$.estadoOperativo")).isEqualTo("DESPACHADA");
    }

    // ------------------------------------------------------------------ 5. RN-16 acceso cruzado y roles

    @Test
    @Order(6)
    void clienteSoloVeLoSuyoYLoAjenoEs404() throws Exception {
        assertThat(get("/api/v1/unidades/" + unidadId, tokens.get("CLIENTE_A")).status()).isEqualTo(200);
        assertThat(get("/api/v1/unidades/" + unidadId, tokens.get("CLIENTE_B")).status()).isEqualTo(404);
        assertThat(get("/api/v1/despachos/" + despachoId, tokens.get("CLIENTE_A")).status()).isEqualTo(200);
        assertThat(get("/api/v1/despachos/" + despachoId, tokens.get("CLIENTE_B")).status()).isEqualTo(404);
        assertThat(get("/api/v1/documentos/" + houseId, tokens.get("CLIENTE_B")).status()).isEqualTo(404);
        // Y el listado del cliente B no incluye la unidad del A.
        Resp lista = get("/api/v1/unidades", tokens.get("CLIENTE_B"));
        assertThat(lista.status()).isEqualTo(200);
        assertThat(lista.str("$.totalElements")).isEqualTo("0");
    }

    @Test
    @Order(7)
    void permisosPorRolYSinToken() throws Exception {
        assertThat(get("/api/v1/unidades", null).status()).isEqualTo(401);
        assertThat(get("/api/v1/unidades", "token.invalido.xxx").status()).isEqualTo(401);
        assertThat(get("/api/v1/usuarios", tokens.get("JEFE")).status()).isEqualTo(403);
        assertThat(get("/api/v1/usuarios", tokens.get("CLIENTE_A")).status()).isEqualTo(403);

        // Cuerpos VÁLIDOS: Spring valida el cuerpo antes de evaluar @PreAuthorize.
        String cliente = "{\"rut\":\"" + rut(78111222) + "\",\"razonSocial\":\"X\",\"tipo\":\"IMPORTADOR\"}";
        String mov = "{\"unidadId\":\"" + unidadId + "\",\"ubicacionDestinoId\":\"" + ubicacion1 + "\",\"version\":1}";
        String ejec = "{\"patente\":\"WXYZ99\",\"conductor\":\"Pedro Soto\",\"codigos\":[\"AAAA-AAAB\"]}";
        assertThat(post("/api/v1/clientes", tokens.get("OP"), cliente).status()).isEqualTo(403);
        assertThat(post("/api/v1/movimientos", tokens.get("CLIENTE_A"), mov).status()).isEqualTo(403);
        assertThat(post("/api/v1/recepciones", tokens.get("ADMIN"), recepcionJson(houseId, 10)).status())
                .isEqualTo(403);
        assertThat(post("/api/v1/despachos/" + despachoId + "/ejecutar", tokens.get("DOC"), ejec).status())
                .isEqualTo(403);
    }

    // ------------------------------------------------------------------ 6. numerador concurrente

    @Test
    @Order(8)
    void comprobantesConcurrentesNoRepitenNumero() throws Exception {
        int n = 6;
        StringBuilder houses = new StringBuilder();
        for (int i = 1; i <= n; i++) {
            houses.append(i > 1 ? "," : "").append("{\"numero\":\"HBL-CONC-").append(i).append("\",\"clienteId\":\"")
                    .append(clienteA).append("\",\"bultosDeclarados\":2,\"pesoDeclaradoKg\":200}");
        }
        Resp doc = post("/api/v1/documentos/consolidado", tokens.get("DOC"),
                "{\"master\":{\"numero\":\"MBL-CONC-001\",\"tipo\":\"MASTER\",\"documentoPadreId\":null,\"clienteId\":\""
                        + clienteA + "\",\"tipoOperacion\":\"IMPORTACION\",\"bultosDeclarados\":" + (n * 2)
                        + ",\"pesoDeclaradoKg\":" + (n * 200) + "},\"houses\":[" + houses + "]}");
        assertThat(doc.status()).as(doc.body()).isEqualTo(201);

        ExecutorService pool = Executors.newFixedThreadPool(n);
        List<Callable<Resp>> tareas = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            String id = doc.str("$.hijos[" + i + "].id");
            tareas.add(() -> post("/api/v1/recepciones", tokens.get("OP"), recepcionJson(id, 2),
                    "Idempotency-Key", UUID.randomUUID().toString()));
        }
        Set<String> numeros = new HashSet<>();
        for (Future<Resp> f : pool.invokeAll(tareas)) {
            Resp r = f.get();
            assertThat(r.status()).as(r.body()).isIn(200, 201);
            numeros.add(r.str("$.comprobante.numero"));
        }
        pool.shutdown();
        // Seis recepciones simultáneas deben producir seis números de comprobante distintos (RN: sin huecos ni duplicados).
        assertThat(numeros).hasSize(n);
    }

    // ------------------------------------------------------------------ 7. endurecimiento

    @Test
    @Order(9)
    void cabecerasDeSeguridadYErroresGenericos() throws Exception {
        Resp h = get("/api/v1/health", null);
        assertThat(h.status()).isEqualTo(200);
        assertThat(h.headers().firstValue("Content-Security-Policy").orElse("")).contains("default-src 'none'");
        assertThat(h.headers().firstValue("X-Content-Type-Options").orElse("")).isEqualTo("nosniff");
        assertThat(h.headers().firstValue("X-Frame-Options").orElse("")).isEqualTo("DENY");
        assertThat(h.headers().firstValue("Referrer-Policy").orElse("")).isEqualTo("no-referrer");
        assertThat(h.headers().firstValue("Cross-Origin-Resource-Policy").orElse("")).isEqualTo("same-origin");

        // Un id mal formado devuelve 400 sin rastros de la pila ni nombres internos.
        Resp malo = get("/api/v1/unidades/no-es-un-uuid", tokens.get("OP"));
        assertThat(malo.status()).isEqualTo(400);
        assertThat(malo.body()).doesNotContain("Exception").doesNotContain("cl.trazaport").doesNotContain("at org.");

        // Sin Swagger ni Actuator expuestos (respuesta 404, no 401: ni siquiera existen).
        for (String ruta : List.of("/swagger-ui/index.html", "/v3/api-docs", "/actuator", "/actuator/env")) {
            assertThat(get(ruta, null).status()).as(ruta).isEqualTo(404);
        }
    }

    @Test
    @Order(10)
    void corsSoloPermiteOrigenesConfigurados() throws Exception {
        var permitido = http("OPTIONS", "/api/v1/unidades", null, null, "Origin", "http://localhost:4200",
                "Access-Control-Request-Method", "GET");
        assertThat(permitido.headers().firstValue("Access-Control-Allow-Origin").orElse(""))
                .isEqualTo("http://localhost:4200");
        var ajeno = http("OPTIONS", "/api/v1/unidades", null, null, "Origin", "https://malo.example",
                "Access-Control-Request-Method", "GET");
        assertThat(ajeno.headers().firstValue("Access-Control-Allow-Origin")).isEmpty();
    }

    // ------------------------------------------------------------------ 8. limitación de intentos (siempre al final)

    @Test
    @Order(99)
    void demasiadosIntentosDeLoginDanTooManyRequests() throws Exception {
        boolean limitado = false;
        for (int i = 0; i < 15 && !limitado; i++) {
            Resp r = post("/api/v1/auth/login", null, "{\"email\":\"x@prueba.cl\",\"password\":\"incorrecta-123\"}");
            limitado = r.status() == 429;
        }
        assertThat(limitado).as("debe responder 429 tras demasiados intentos").isTrue();
    }
}
