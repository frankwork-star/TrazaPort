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
 * T-062 contra PostgreSQL real: desconsolidación de contenedores (RN-09).
 * Usa su propia base de pruebas (trazaport_e62) para no chocar con las otras clases de integración.
 * Las pruebas son secuenciales y comparten datos: no las reordenes. Se omite sola si no hay Docker.
 */
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
            "spring.datasource.url=jdbc:tc:postgresql:16-alpine:///trazaport_e62?TC_DAEMON=true",
            "spring.datasource.username=test",
            "spring.datasource.password=test",
            "spring.flyway.url=jdbc:tc:postgresql:16-alpine:///trazaport_e62?TC_DAEMON=true",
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
class IntegracionDesconsolidacionTest {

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

    @Test
    @Order(1)
    void preparaUnContenedorRecibidoConUnFaltante() throws Exception {
        tokens.put("ADMIN", login("admin@prueba.cl", "ClaveAdmin-2026x"));
        tokens.put("JEFE", crearUsuarioYToken("jefe", "JEFE_OPERACIONES", null));
        tokens.put("DOC", crearUsuarioYToken("doc", "ENCARGADO_DOCUMENTAL", null));
        tokens.put("OP", crearUsuarioYToken("op", "OPERADOR", null));
        clienteA = crearCliente("76123456", "Importadora A");
        tokens.put("CLIENTE", crearUsuarioYToken("cliente", "CLIENTE", clienteA));

        Resp doc = post("/api/v1/documentos/consolidado", tokens.get("DOC"),
                "{\"master\":{\"numero\":\"MBL-E62-001\",\"tipo\":\"MASTER\",\"documentoPadreId\":null,\"clienteId\":\""
                        + clienteA + "\",\"tipoOperacion\":\"IMPORTACION\",\"bultosDeclarados\":4,\"pesoDeclaradoKg\":400},"
                        + "\"houses\":[{\"numero\":\"HBL-E62-001\",\"clienteId\":\"" + clienteA
                        + "\",\"bultosDeclarados\":4,\"pesoDeclaradoKg\":400}]}");
        assertThat(doc.status()).as(doc.body()).isEqualTo(201);
        houseId = doc.str("$.hijos[0].id");

        Resp cont = post("/api/v1/contenedores", tokens.get("DOC"), "{\"numero\":\"" + numeroContenedor("TESU123456")
                + "\",\"tipoTamano\":\"40HC\",\"documentoId\":\"" + doc.str("$.documento.id") + "\",\"sello\":\"S-1\"}");
        assertThat(cont.status()).as(cont.body()).isEqualTo(201);
        contenedorId = cont.str("$.id");

        // Se reciben 3 de los 4 bultos declarados (300 de 400 kg: peso proporcional, sin diferencia de peso),
        // dentro del contenedor. Un faltante exige observaciones (RN-03).
        String json = recepcionJson(houseId, 3);
        json = "{\"contenedorId\":\"" + contenedorId + "\",\"observaciones\":\"Falta un bulto\"," + json.substring(1);
        Resp rec = post("/api/v1/recepciones", tokens.get("OP"), json, "Idempotency-Key", UUID.randomUUID().toString());
        assertThat(rec.status()).as(rec.body()).isIn(200, 201);
        unidadId = rec.str("$.unidades[0].id");
        assertThat(get("/api/v1/contenedores?estado=RECIBIDO", tokens.get("OP")).str("$.totalElements")).isEqualTo("1");
    }

    @Test
    @Order(2)
    void soloElOperadorDesconsolida() throws Exception {
        assertThat(post("/api/v1/contenedores/" + contenedorId + "/desconsolidar", tokens.get("DOC"), "{}").status())
                .isEqualTo(403);
        assertThat(post("/api/v1/contenedores/" + contenedorId + "/desconsolidar", tokens.get("CLIENTE"), "{}").status())
                .isEqualTo(403);
    }

    @Test
    @Order(3)
    void unaDiferenciaExigeConfirmarYAbreLaIncidencia() throws Exception {
        Resp sin = post("/api/v1/contenedores/" + contenedorId + "/desconsolidar", tokens.get("OP"), "{}");
        assertThat(sin.status()).as(sin.body()).isEqualTo(422);
        assertThat(sin.str("$.codigo")).isEqualTo("RN_DESCONSOLIDACION_SUMA");
        // Nada cambió: sigue RECIBIDO.
        assertThat(get("/api/v1/contenedores?estado=RECIBIDO", tokens.get("OP")).str("$.totalElements")).isEqualTo("1");

        Resp ok = post("/api/v1/contenedores/" + contenedorId + "/desconsolidar", tokens.get("OP"),
                "{\"confirmarDiferencia\":true,\"observaciones\":\"Se abrió el contenedor\"}");
        assertThat(ok.status()).as(ok.body()).isEqualTo(200);
        assertThat(ok.str("$.estado")).isEqualTo("DESCONSOLIDADO");
        assertThat(ok.str("$.bultosDeclarados")).isEqualTo("4");
        assertThat(ok.str("$.bultosRecibidos")).isEqualTo("3");
        assertThat(ok.str("$.diferencia")).isEqualTo("-1");
        assertThat(ok.str("$.incidenciaId")).isNotBlank();

        assertThat(get("/api/v1/contenedores?estado=DESCONSOLIDADO", tokens.get("OP")).str("$.totalElements")).isEqualTo("1");
        assertThat(get("/api/v1/contenedores?estado=RECIBIDO", tokens.get("OP")).str("$.totalElements")).isEqualTo("0");

        Resp inc = get("/api/v1/incidencias?tipo=FALTANTE", tokens.get("JEFE"));
        assertThat(inc.body()).contains("Desconsolidación del contenedor");

        assertThat(get("/api/v1/unidades/" + unidadId + "/historial", tokens.get("OP")).body()).contains("DESCONSOLIDACION");
    }

    @Test
    @Order(4)
    void unContenedorYaDesconsolidadoNoSeVuelveADesconsolidar() throws Exception {
        Resp r = post("/api/v1/contenedores/" + contenedorId + "/desconsolidar", tokens.get("OP"),
                "{\"confirmarDiferencia\":true}");
        assertThat(r.status()).isEqualTo(422);
        assertThat(r.str("$.codigo")).isEqualTo("RN_DESCONSOLIDACION_ESTADO");
    }
}
