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
 * T-048 contra PostgreSQL real: reemplazo de comprobante con versionado (RN-19).
 * Usa su propia base de pruebas (trazaport_e48) para no chocar con los datos de IntegracionApiTest.
 * Las pruebas son secuenciales y comparten datos: no las reordenes. Se omite sola si no hay Docker.
 */
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
            "spring.datasource.url=jdbc:tc:postgresql:16-alpine:///trazaport_e48?TC_DAEMON=true",
            "spring.datasource.username=test",
            "spring.datasource.password=test",
            "spring.flyway.url=jdbc:tc:postgresql:16-alpine:///trazaport_e48?TC_DAEMON=true",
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
class IntegracionComprobantesTest {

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
    private static String recepcionId;
    private static String comprobanteId;
    private static String numeroOriginal;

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
                "{\"master\":{\"numero\":\"MBL-E48-001\",\"tipo\":\"MASTER\",\"documentoPadreId\":null,\"clienteId\":\""
                        + clienteA + "\",\"tipoOperacion\":\"IMPORTACION\",\"bultosDeclarados\":4,\"pesoDeclaradoKg\":400},"
                        + "\"houses\":[{\"numero\":\"HBL-E48-001\",\"clienteId\":\"" + clienteA
                        + "\",\"bultosDeclarados\":4,\"pesoDeclaradoKg\":400}]}");
        assertThat(doc.status()).as(doc.body()).isEqualTo(201);
        houseId = doc.str("$.hijos[0].id");
        Resp rec = post("/api/v1/recepciones", tokens.get("OP"), recepcionJson(houseId, 4),
                "Idempotency-Key", UUID.randomUUID().toString());
        assertThat(rec.status()).as(rec.body()).isIn(200, 201);
        unidadId = rec.str("$.unidades[0].id");
        recepcionId = rec.str("$.id");
        Resp det = get("/api/v1/recepciones/" + recepcionId, tokens.get("JEFE"));
        assertThat(det.status()).as(det.body()).isEqualTo(200);
        comprobanteId = det.str("$.comprobante.id");
        numeroOriginal = det.str("$.comprobante.numero");
    }

    private static String reemplazo(String ref, String motivo, String tipo, String peso, int bultos) {
        return "{\"refAutorizacionAduana\":\"" + ref + "\",\"motivo\":\"" + motivo + "\",\"tipoPeso\":\"" + tipo
                + "\",\"pesoKg\":" + peso + ",\"bultos\":" + bultos + "}";
    }

    private static String segundoId;

    @Test
    @Order(2)
    void soloJefeYDocumentalReemplazan() throws Exception {
        String ruta = "/api/v1/comprobantes/" + comprobanteId + "/reemplazo";
        String cuerpo = reemplazo("ADU-1", "Pesaje en bascula", "VERIFICADO", "395.50", 4);
        assertThat(post(ruta, tokens.get("OP"), cuerpo).status()).isEqualTo(403);
        assertThat(post(ruta, tokens.get("INV"), cuerpo).status()).isEqualTo(403);
        assertThat(post(ruta, tokens.get("CLIENTE"), cuerpo).status()).isEqualTo(403);
        assertThat(post(ruta, null, cuerpo).status()).isEqualTo(401);
    }

    @Test
    @Order(3)
    void sinAutorizacionMotivoOCambiosSeRechaza() throws Exception {
        String ruta = "/api/v1/comprobantes/" + comprobanteId + "/reemplazo";
        assertThat(post(ruta, tokens.get("DOC"), reemplazo("", "motivo", "VERIFICADO", "395.50", 4)).status()).isEqualTo(422);
        assertThat(post(ruta, tokens.get("DOC"), reemplazo("ADU-1", "", "VERIFICADO", "395.50", 4)).status()).isEqualTo(422);
        Resp igual = post(ruta, tokens.get("DOC"), reemplazo("ADU-1", "Sin cambios", "DOCUMENTAL", "400", 4));
        assertThat(igual.status()).as(igual.body()).isEqualTo(422);
        assertThat(igual.str("$.codigo")).isEqualTo("RN_COMPROBANTE_REEMPLAZO");
        assertThat(post("/api/v1/comprobantes/" + UUID.randomUUID() + "/reemplazo", tokens.get("DOC"),
                reemplazo("ADU-1", "motivo", "VERIFICADO", "395.50", 4)).status()).isEqualTo(404);
    }

    @Test
    @Order(4)
    void elReemplazoConservaNumeroYFechaYAnulaLaAnterior() throws Exception {
        Resp r = post("/api/v1/comprobantes/" + comprobanteId + "/reemplazo", tokens.get("DOC"),
                reemplazo("ADU-1", "Pesaje en bascula", "VERIFICADO", "395.50", 4));
        assertThat(r.status()).as(r.body()).isEqualTo(201);
        assertThat(r.str("$.version")).isEqualTo("2");
        assertThat(r.str("$.numero")).isEqualTo(numeroOriginal);
        assertThat(r.str("$.tipoPeso")).isEqualTo("VERIFICADO");
        assertThat(r.str("$.refAutorizacionAduana")).isEqualTo("ADU-1");
        assertThat(r.str("$.reemplazaA")).isEqualTo(comprobanteId);
        segundoId = r.str("$.id");

        // Misma fecha de emisión (comparada en la base: la serialización puede variar).
        Integer iguales = jdbc.queryForObject(
                "SELECT count(DISTINCT fecha_emision) FROM comprobantes_recepcion WHERE recepcion_id = ?::uuid",
                Integer.class, recepcionId);
        assertThat(iguales).isEqualTo(1);

        Resp v = get("/api/v1/recepciones/" + recepcionId + "/comprobantes", tokens.get("JEFE"));
        assertThat(v.status()).as(v.body()).isEqualTo(200);
        assertThat(v.tam("$")).isEqualTo(2);
        assertThat(v.str("$[0].version")).isEqualTo("2");
        assertThat(v.str("$[0].anulado")).isEqualTo("false");
        assertThat(v.str("$[1].version")).isEqualTo("1");
        assertThat(v.str("$[1].anulado")).isEqualTo("true");

        // La recepción muestra la versión vigente y las unidades apuntan a ella.
        assertThat(get("/api/v1/recepciones/" + recepcionId, tokens.get("JEFE")).str("$.comprobante.version")).isEqualTo("2");
        String enUnidad = jdbc.queryForObject("SELECT comprobante_id::text FROM unidades_logisticas WHERE id = ?::uuid",
                String.class, unidadId);
        assertThat(enUnidad).isEqualTo(segundoId);
    }

    @Test
    @Order(5)
    void unaVersionAnuladaNoSeReemplazaYLaVigenteSi() throws Exception {
        Resp anulada = post("/api/v1/comprobantes/" + comprobanteId + "/reemplazo", tokens.get("JEFE"),
                reemplazo("ADU-2", "Otro intento", "VERIFICADO", "390", 4));
        assertThat(anulada.status()).isEqualTo(422);
        assertThat(anulada.str("$.codigo")).isEqualTo("RN_COMPROBANTE_REEMPLAZO");

        Resp v3 = post("/api/v1/comprobantes/" + segundoId + "/reemplazo", tokens.get("JEFE"),
                reemplazo("ADU-2", "Correccion de bultos", "VERIFICADO", "395.50", 3));
        assertThat(v3.status()).as(v3.body()).isEqualTo(201);
        assertThat(v3.str("$.version")).isEqualTo("3");
        assertThat(v3.str("$.numero")).isEqualTo(numeroOriginal);
        segundoId = v3.str("$.id");
    }

    @Test
    @Order(6)
    void dosReemplazosSimultaneosSoloUnoProspera() throws Exception {
        java.util.List<java.util.concurrent.Callable<Resp>> tareas = new java.util.ArrayList<>();
        for (int i = 0; i < 2; i++) {
            final int n = i;
            tareas.add(() -> post("/api/v1/comprobantes/" + segundoId + "/reemplazo", tokens.get("JEFE"),
                    reemplazo("ADU-C" + n, "Concurrente " + n, "VERIFICADO", "380." + n, 3)));
        }
        java.util.concurrent.ExecutorService pool = java.util.concurrent.Executors.newFixedThreadPool(2);
        int creados = 0;
        int rechazados = 0;
        for (var f : pool.invokeAll(tareas)) {
            int st = f.get().status();
            if (st == 201) {
                creados++;
            } else if (st == 422) {
                rechazados++;
            }
        }
        pool.shutdown();
        assertThat(creados).isEqualTo(1);
        assertThat(rechazados).isEqualTo(1);
        assertThat(get("/api/v1/recepciones/" + recepcionId + "/comprobantes", tokens.get("JEFE")).tam("$")).isEqualTo(4);
        Integer vigentes = jdbc.queryForObject(
                "SELECT count(*) FROM comprobantes_recepcion WHERE recepcion_id = ?::uuid AND anulado = false",
                Integer.class, recepcionId);
        assertThat(vigentes).isEqualTo(1);
    }

    @Test
    @Order(7)
    void elHistorialSoloLoVeElPersonal() throws Exception {
        String ruta = "/api/v1/recepciones/" + recepcionId + "/comprobantes";
        assertThat(get(ruta, tokens.get("CLIENTE")).status()).isEqualTo(403);
        assertThat(get(ruta, tokens.get("OP")).status()).isEqualTo(200);
        assertThat(get(ruta, tokens.get("ADMIN")).status()).isEqualTo(200);
    }
}
