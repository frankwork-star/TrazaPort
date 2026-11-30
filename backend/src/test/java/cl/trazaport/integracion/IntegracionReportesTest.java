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
 * Épica 8 (T-080, T-081, T-082) contra PostgreSQL real: informes de faltantes/sobrantes, subastables y recepcionadas.
 * Usa su propia base de pruebas (trazaport_e8) para no chocar con los datos de IntegracionApiTest.
 * Las pruebas son secuenciales y comparten datos: no las reordenes. Se omite sola si no hay Docker.
 */
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
            "spring.datasource.url=jdbc:tc:postgresql:16-alpine:///trazaport_e8?TC_DAEMON=true",
            "spring.datasource.username=test",
            "spring.datasource.password=test",
            "spring.flyway.url=jdbc:tc:postgresql:16-alpine:///trazaport_e8?TC_DAEMON=true",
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
class IntegracionReportesTest {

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

    @org.springframework.beans.factory.annotation.Autowired
    org.springframework.jdbc.core.JdbcTemplate jdbc;

    private final HttpClient cliente = HttpClient.newHttpClient();

    private static final Map<String, String> tokens = new HashMap<>();
    private static String clienteA;
    private static String houseId;
    private static String unidadId;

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


    String crearUsuarioYToken(String alias, String rol, String clienteId) throws Exception {
        crearUsuario(alias + "@prueba.cl", rol, clienteId);
        return login(alias + "@prueba.cl", PASS);
    }

    @Test
    @Order(1)
    void preparaUnaUnidadRecibida() throws Exception {
        tokens.put("ADMIN", login("admin@prueba.cl", "ClaveAdmin-2026x"));
        tokens.put("JEFE", crearUsuarioYToken("jefe", "JEFE_OPERACIONES", null));
        tokens.put("DOC", crearUsuarioYToken("doc", "ENCARGADO_DOCUMENTAL", null));
        tokens.put("OP", crearUsuarioYToken("op", "OPERADOR", null));
        tokens.put("INV", crearUsuarioYToken("inv", "ENCARGADO_INVENTARIO", null));
        tokens.put("JEFE2", crearUsuarioYToken("jefe2", "JEFE_OPERACIONES", null));
        clienteA = crearCliente("76123456", "Importadora A");
        tokens.put("CLIENTE", crearUsuarioYToken("cliente", "CLIENTE", clienteA));

        Resp doc = post("/api/v1/documentos/consolidado", tokens.get("DOC"),
                "{\"master\":{\"numero\":\"MBL-E8-001\",\"tipo\":\"MASTER\",\"documentoPadreId\":null,\"clienteId\":\""
                        + clienteA + "\",\"tipoOperacion\":\"IMPORTACION\",\"bultosDeclarados\":4,\"pesoDeclaradoKg\":400},"
                        + "\"houses\":[{\"numero\":\"HBL-E8-001\",\"clienteId\":\"" + clienteA
                        + "\",\"bultosDeclarados\":4,\"pesoDeclaradoKg\":400}]}");
        assertThat(doc.status()).as(doc.body()).isEqualTo(201);
        houseId = doc.str("$.hijos[0].id");
        String json = recepcionJson(houseId, 3);
        json = "{\"observaciones\":\"Falta un bulto\"," + json.substring(1);
        Resp rec = post("/api/v1/recepciones", tokens.get("OP"), json,
                "Idempotency-Key", UUID.randomUUID().toString());
        assertThat(rec.status()).as(rec.body()).isIn(200, 201);
        unidadId = rec.str("$.unidades[0].id");
    }

    @Test
    @Order(2)
    void soloElPersonalAutorizadoVeLosInformes() throws Exception {
        for (String ruta : new String[] {"faltantes-sobrantes", "subastables", "recepcionadas", "no-entregadas"}) {
            assertThat(get("/api/v1/reportes/" + ruta, tokens.get("OP")).status()).as(ruta).isEqualTo(403);
            assertThat(get("/api/v1/reportes/" + ruta, tokens.get("CLIENTE")).status()).as(ruta).isEqualTo(403);
            assertThat(get("/api/v1/reportes/" + ruta, null).status()).as(ruta).isEqualTo(401);
            assertThat(get("/api/v1/reportes/" + ruta, tokens.get("DOC")).status()).as(ruta).isEqualTo(200);
            assertThat(get("/api/v1/reportes/" + ruta, tokens.get("INV")).status()).as(ruta).isEqualTo(200);
            assertThat(get("/api/v1/reportes/" + ruta, tokens.get("JEFE")).status()).as(ruta).isEqualTo(200);
        }
    }

    @Test
    @Order(3)
    void losFaltantesCoincidenConLasIncidencias() throws Exception {
        Resp r = get("/api/v1/reportes/faltantes-sobrantes", tokens.get("JEFE"));
        assertThat(r.status()).as(r.body()).isEqualTo(200);
        assertThat(r.tam("$")).isEqualTo(1);
        assertThat(r.str("$[0].documento")).isEqualTo("HBL-E8-001");
        assertThat(r.str("$[0].bultosFaltantes")).isEqualTo("1");
        assertThat(r.str("$[0].bultosSobrantes")).isEqualTo("0");
        assertThat(Double.parseDouble(r.str("$[0].kilosFaltantes"))).isEqualTo(100.0);

        // Coincide con la incidencia de faltante registrada en la recepción.
        Resp inc = get("/api/v1/incidencias?tipo=FALTANTE", tokens.get("JEFE"));
        assertThat(inc.str("$.totalElements")).isEqualTo("1");

        // Fuera del rango no aparece nada; un rango invertido se rechaza.
        assertThat(get("/api/v1/reportes/faltantes-sobrantes?desde=2000-01-01&hasta=2000-01-31", tokens.get("JEFE")).tam("$"))
                .isEqualTo(0);
        Resp malo = get("/api/v1/reportes/faltantes-sobrantes?desde=2026-02-01&hasta=2026-01-01", tokens.get("JEFE"));
        assertThat(malo.status()).isEqualTo(422);
        assertThat(malo.str("$.codigo")).isEqualTo("RN_REPORTE_RANGO");
    }

    @Test
    @Order(4)
    void elCsvSeDescargaConAcceptTextCsv() throws Exception {
        Resp r = http("GET", "/api/v1/reportes/faltantes-sobrantes", tokens.get("JEFE"), null, "Accept", "text/csv");
        assertThat(r.status()).as(r.body()).isEqualTo(200);
        assertThat(r.headers().firstValue("Content-Type").orElse("")).startsWith("text/csv");
        assertThat(r.headers().firstValue("Content-Disposition").orElse("")).contains("faltantes-sobrantes.csv");
        assertThat(r.body()).startsWith("\uFEFFManifiesto;Documento;Cliente;Bultos faltantes");
        assertThat(r.body()).contains("HBL-E8-001");
    }

    @Test
    @Order(5)
    void soloSeListanSubastablesConElPlazoVencido() throws Exception {
        // Recién recibida: el plazo de 90 días no ha vencido.
        assertThat(get("/api/v1/reportes/subastables", tokens.get("JEFE")).tam("$")).isEqualTo(0);

        jdbc.update("UPDATE unidades_logisticas SET fecha_limite_deposito = CURRENT_DATE - 5 WHERE id = ?::uuid", unidadId);
        Resp r = get("/api/v1/reportes/subastables", tokens.get("JEFE"));
        assertThat(r.tam("$")).isEqualTo(1);
        assertThat(Integer.parseInt(r.str("$[0].diasVencida"))).isBetween(4, 6);

        // Con prórroga vigente deja de ser subastable (RN-06).
        jdbc.update("UPDATE unidades_logisticas SET prorroga_hasta = CURRENT_DATE + 10, prorroga_ref = 'PRORROGA-1' WHERE id = ?::uuid",
                unidadId);
        assertThat(get("/api/v1/reportes/subastables", tokens.get("JEFE")).tam("$")).isEqualTo(0);
        jdbc.update("UPDATE unidades_logisticas SET prorroga_hasta = NULL, prorroga_ref = NULL WHERE id = ?::uuid", unidadId);

        // El CSV exportado queda auditado.
        Resp csv = http("GET", "/api/v1/reportes/subastables", tokens.get("JEFE"), null, "Accept", "text/csv");
        assertThat(csv.status()).isEqualTo(200);
        Integer n = jdbc.queryForObject("SELECT count(*) FROM auditoria WHERE accion = 'REPORTE_EXPORTADO'", Integer.class);
        assertThat(n).isGreaterThanOrEqualTo(1);
    }

    @Test
    @Order(6)
    void recepcionadasFiltraPorRangoYNoEntregadasExcluyeLoDespachado() throws Exception {
        assertThat(get("/api/v1/reportes/recepcionadas", tokens.get("DOC")).tam("$")).isEqualTo(1);
        assertThat(get("/api/v1/reportes/recepcionadas?desde=2000-01-01&hasta=2000-12-31", tokens.get("DOC")).tam("$"))
                .isEqualTo(0);
        String hoy = java.time.LocalDate.now(java.time.ZoneId.of("America/Santiago")).toString();
        assertThat(get("/api/v1/reportes/recepcionadas?desde=" + hoy + "&hasta=" + hoy, tokens.get("DOC")).tam("$"))
                .isEqualTo(1);
        assertThat(get("/api/v1/reportes/no-entregadas", tokens.get("DOC")).tam("$")).isEqualTo(1);

        jdbc.update("UPDATE unidades_logisticas SET estado_operativo = 'DESPACHADA' WHERE id = ?::uuid", unidadId);
        assertThat(get("/api/v1/reportes/no-entregadas", tokens.get("DOC")).tam("$")).isEqualTo(0);
        Resp todas = get("/api/v1/reportes/recepcionadas", tokens.get("DOC"));
        assertThat(todas.tam("$")).isEqualTo(1);
        assertThat(todas.str("$[0].entregada")).isEqualTo("true");
    }
}
