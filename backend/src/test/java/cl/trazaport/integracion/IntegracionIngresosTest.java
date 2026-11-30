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
 * T-035 contra PostgreSQL real: búsqueda de ingresos esperados para portería (BL, contenedor, patente).
 * Base propia (trazaport_e35). Las pruebas son secuenciales y comparten datos: no las reordenes.
 */
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
            "spring.datasource.url=jdbc:tc:postgresql:16-alpine:///trazaport_e35?TC_DAEMON=true",
            "spring.datasource.username=test",
            "spring.datasource.password=test",
            "spring.flyway.url=jdbc:tc:postgresql:16-alpine:///trazaport_e35?TC_DAEMON=true",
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
class IntegracionIngresosTest {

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

    private static final Map<String, String> tokens = new HashMap<>();
    private static String clienteA;
    private static String houseId;
    private static String unidadId;
    private static String contenedorId;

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

    /** Número de contenedor válido (ISO 6346) para la prueba. */
    static String numeroContenedor(String primeras10) {
        int suma = 0;
        for (int i = 0; i < primeras10.length(); i++) {
            char c = primeras10.charAt(i);
            int valor;
            if (Character.isDigit(c)) {
                valor = c - '0';
            } else {
                valor = 10;
                for (char k = 'A'; k < c; k++) {
                    valor++;
                    if (valor % 11 == 0) {
                        valor++;
                    }
                }
            }
            suma += valor * (1 << i);
        }
        return primeras10 + ((suma % 11) % 10);
    }

    private static String masterId;

    @Test
    @Order(1)
    void preparaUnDocumentoEsperadoHoy() throws Exception {
        tokens.put("ADMIN", login("admin@prueba.cl", "ClaveAdmin-2026x"));
        tokens.put("JEFE", crearUsuarioYToken("jefe", "JEFE_OPERACIONES", null));
        tokens.put("DOC", crearUsuarioYToken("doc", "ENCARGADO_DOCUMENTAL", null));
        tokens.put("OP", crearUsuarioYToken("op", "OPERADOR", null));
        tokens.put("POR", crearUsuarioYToken("por", "PORTERIA", null));
        clienteA = crearCliente("76123456", "Importadora A");
        tokens.put("CLIENTE", crearUsuarioYToken("cliente", "CLIENTE", clienteA));

        String hoy = java.time.LocalDate.now(java.time.ZoneId.of("America/Santiago")).toString();
        Resp doc = post("/api/v1/documentos/consolidado", tokens.get("DOC"),
                "{\"master\":{\"numero\":\"MBL-E35-001\",\"tipo\":\"MASTER\",\"documentoPadreId\":null,\"clienteId\":\""
                        + clienteA + "\",\"tipoOperacion\":\"IMPORTACION\",\"bultosDeclarados\":4,\"pesoDeclaradoKg\":400,"
                        + "\"fechaArriboEstimada\":\"" + hoy + "\"},"
                        + "\"houses\":[{\"numero\":\"HBL-E35-001\",\"clienteId\":\"" + clienteA
                        + "\",\"bultosDeclarados\":4,\"pesoDeclaradoKg\":400}]}");
        assertThat(doc.status()).as(doc.body()).isEqualTo(201);
        houseId = doc.str("$.hijos[0].id");
        masterId = doc.str("$.documento.id");

        Resp cont = post("/api/v1/contenedores", tokens.get("DOC"), "{\"numero\":\"" + numeroContenedor("TESU123456")
                + "\",\"tipoTamano\":\"40HC\",\"documentoId\":\"" + masterId + "\",\"sello\":\"S-1\"}");
        assertThat(cont.status()).as(cont.body()).isEqualTo(201);
    }

    @Test
    @Order(2)
    void soloElPersonalDelRecintoConsulta() throws Exception {
        assertThat(get("/api/v1/ingresos-esperados", null).status()).isEqualTo(401);
        assertThat(get("/api/v1/ingresos-esperados", tokens.get("CLIENTE")).status()).isEqualTo(403);
        assertThat(get("/api/v1/ingresos-esperados", tokens.get("POR")).status()).isEqualTo(200);
        assertThat(get("/api/v1/ingresos-esperados", tokens.get("OP")).status()).isEqualTo(200);
    }

    @Test
    @Order(3)
    void sinTextoListaLoQueSeEsperaYAunNoLlega() throws Exception {
        Resp r = get("/api/v1/ingresos-esperados", tokens.get("POR"));
        assertThat(r.status()).as(r.body()).isEqualTo(200);
        assertThat(r.tam("$")).isEqualTo(1);
        assertThat(r.str("$[0].numero")).isEqualTo("MBL-E35-001");
        assertThat(r.str("$[0].estadoIngreso")).isEqualTo("ESPERADO");
        assertThat(r.str("$[0].contenedores")).startsWith("TESU");
    }

    @Test
    @Order(4)
    void seEncuentraPorBlMasterBlHouseOContenedor() throws Exception {
        assertThat(get("/api/v1/ingresos-esperados?q=mbl-e35", tokens.get("POR")).tam("$")).isEqualTo(1);
        assertThat(get("/api/v1/ingresos-esperados?q=HBL-E35-001", tokens.get("POR")).tam("$")).isEqualTo(1);
        assertThat(get("/api/v1/ingresos-esperados?q=TESU", tokens.get("POR")).tam("$")).isEqualTo(1);
        assertThat(get("/api/v1/ingresos-esperados?q=NOEXISTE", tokens.get("POR")).tam("$")).isEqualTo(0);
        // Los comodines del LIKE no son comodines para el usuario.
        assertThat(get("/api/v1/ingresos-esperados?q=%25", tokens.get("POR")).tam("$")).isEqualTo(0);
        // Texto demasiado largo.
        assertThat(get("/api/v1/ingresos-esperados?q=" + "x".repeat(41), tokens.get("POR")).status()).isEqualTo(422);
    }

    @Test
    @Order(5)
    void tras_la_recepcion_figuraComoRecibidoYSeBuscaPorPatente() throws Exception {
        Resp rec = post("/api/v1/recepciones", tokens.get("OP"), recepcionJson(houseId, 4),
                "Idempotency-Key", UUID.randomUUID().toString());
        assertThat(rec.status()).as(rec.body()).isIn(200, 201);

        // La patente se busca sin importar guiones ni mayúsculas (se recibió con ABCD12).
        Resp porPatente = get("/api/v1/ingresos-esperados?q=ab-cd12", tokens.get("POR"));
        assertThat(porPatente.status()).as(porPatente.body()).isEqualTo(200);
        assertThat(porPatente.tam("$")).isEqualTo(1);
        assertThat(porPatente.str("$[0].estadoIngreso")).isEqualTo("RECIBIDO");
        assertThat(porPatente.str("$[0].ultimaPatente")).isEqualTo("ABCD12");

        // Ya no figura entre los pendientes de llegar.
        assertThat(get("/api/v1/ingresos-esperados", tokens.get("POR")).tam("$")).isEqualTo(0);
        // Una patente que no corresponde no encuentra nada.
        assertThat(get("/api/v1/ingresos-esperados?q=ZZZZ99", tokens.get("POR")).tam("$")).isEqualTo(0);
    }
}
