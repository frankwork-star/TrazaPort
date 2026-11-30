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
 * T-034 contra PostgreSQL real: importación CSV de manifiestos con validación fila a fila.
 * Usa su propia base de pruebas (trazaport_e34) para no chocar con los datos de IntegracionApiTest.
 * Las pruebas son secuenciales y comparten datos: no las reordenes. Se omite sola si no hay Docker.
 */
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
            "spring.datasource.url=jdbc:tc:postgresql:16-alpine:///trazaport_e34?TC_DAEMON=true",
            "spring.datasource.username=test",
            "spring.datasource.password=test",
            "spring.flyway.url=jdbc:tc:postgresql:16-alpine:///trazaport_e34?TC_DAEMON=true",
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
class IntegracionImportacionTest {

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

    private static final String ENC = "numero;tipo;numeroPadre;rutCliente;tipoOperacion;bultos;pesoKg\n";

    private static String rutCliente;

    /** POST multipart/form-data con el campo «archivo». */
    Resp subir(String token, byte[] contenido) throws Exception {
        String limite = "----trazaport" + System.nanoTime();
        var out = new java.io.ByteArrayOutputStream();
        out.write(("--" + limite + "\r\nContent-Disposition: form-data; name=\"archivo\"; filename=\"manifiesto.csv\"\r\n"
                + "Content-Type: text/csv\r\n\r\n").getBytes(java.nio.charset.StandardCharsets.UTF_8));
        out.write(contenido);
        out.write(("\r\n--" + limite + "--\r\n").getBytes(java.nio.charset.StandardCharsets.UTF_8));
        var b = java.net.http.HttpRequest.newBuilder(java.net.URI.create("http://localhost:" + puerto + "/api/v1/documentos/importar"))
                .header("Content-Type", "multipart/form-data; boundary=" + limite)
                .POST(java.net.http.HttpRequest.BodyPublishers.ofByteArray(out.toByteArray()));
        if (token != null) {
            b.header("Authorization", "Bearer " + token);
        }
        var r = cliente.send(b.build(), java.net.http.HttpResponse.BodyHandlers.ofString());
        return new Resp(r.statusCode(), r.body(), r.headers());
    }

    Resp subir(String token, String csv) throws Exception {
        return subir(token, csv.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }

    @Test
    @Order(1)
    void preparaUsuariosYCliente() throws Exception {
        tokens.put("ADMIN", login("admin@prueba.cl", "ClaveAdmin-2026x"));
        tokens.put("JEFE", crearUsuarioYToken("jefe", "JEFE_OPERACIONES", null));
        tokens.put("DOC", crearUsuarioYToken("doc", "ENCARGADO_DOCUMENTAL", null));
        tokens.put("OP", crearUsuarioYToken("op", "OPERADOR", null));
        clienteA = crearCliente("76123456", "Importadora A");
        tokens.put("CLIENTE", crearUsuarioYToken("cliente", "CLIENTE", clienteA));
        rutCliente = rut(76123456);
    }

    @Test
    @Order(2)
    void soloElEncargadoDocumentalImporta() throws Exception {
        String csv = ENC + "MBL-E34-000;MASTER;;" + rutCliente + ";IMPORTACION;4;400\n";
        assertThat(subir(null, csv).status()).isEqualTo(401);
        assertThat(subir(tokens.get("OP"), csv).status()).isEqualTo(403);
        assertThat(subir(tokens.get("CLIENTE"), csv).status()).isEqualTo(403);
        assertThat(subir(tokens.get("JEFE"), csv).status()).isEqualTo(403);
        // Ninguno de los rechazos dejó datos.
        assertThat(get("/api/v1/documentos?q=E34-000", tokens.get("DOC")).str("$.totalElements")).isEqualTo("0");
    }

    @Test
    @Order(3)
    void importaLasFilasValidasYListaLasInvalidasConSuNumeroDeFila() throws Exception {
        String csv = ENC
                + "MBL-E34-001;MASTER;;" + rutCliente + ";IMPORTACION;4;400\n"
                + "HBL-E34-001;HOUSE;MBL-E34-001;" + rutCliente + ";IMPORTACION;2;200\n"
                + "HBL-E34-002;HOUSE;MBL-E34-001;" + rut(11111111) + ";IMPORTACION;1;100\n"
                + "HBL-E34-003;HOUSE;MBL-E34-001;" + rutCliente + ";IMPORTACION;2;200,5\n"
                + "HBL-E34-004;HOUSE;MBL-E34-001;" + rutCliente + ";IMPORTACION;1;100\n";
        Resp r = subir(tokens.get("DOC"), csv);
        assertThat(r.status()).as(r.body()).isEqualTo(200);
        assertThat(r.str("$.filasTotal")).isEqualTo("5");
        // Master, HBL-001 y HBL-004 caben; HBL-002 tiene un RUT desconocido; HBL-003 (+2 bultos, 200,5 kg) excede al master.
        assertThat(r.str("$.filasOk")).isEqualTo("3");
        assertThat(r.tam("$.errores")).isEqualTo(2);
        assertThat(r.str("$.errores[0].fila")).isEqualTo("4");
        assertThat(r.str("$.errores[0].numero")).isEqualTo("HBL-E34-002");
        assertThat(r.str("$.errores[0].campo")).isEqualTo("rutCliente");
        assertThat(r.str("$.errores[1].fila")).isEqualTo("5");
        assertThat(r.str("$.errores[1].numero")).isEqualTo("HBL-E34-003");

        Resp lista = get("/api/v1/documentos?q=E34-00", tokens.get("DOC"));
        assertThat(lista.str("$.totalElements")).isEqualTo("3");
    }

    @Test
    @Order(4)
    void volverASubirElMismoArchivoNoDuplicaNada() throws Exception {
        String csv = ENC + "MBL-E34-001;MASTER;;" + rutCliente + ";IMPORTACION;4;400\n";
        Resp r = subir(tokens.get("DOC"), csv);
        assertThat(r.status()).isEqualTo(200);
        assertThat(r.str("$.filasOk")).isEqualTo("0");
        assertThat(r.tam("$.errores")).isEqualTo(1);
        assertThat(get("/api/v1/documentos?q=E34-001", tokens.get("DOC")).str("$.totalElements")).isEqualTo("2");
    }

    @Test
    @Order(5)
    void unHouseAntesDeSuMasterSeRechaza() throws Exception {
        String csv = ENC
                + "HBL-E34-010;HOUSE;MBL-E34-010;" + rutCliente + ";IMPORTACION;1;100\n"
                + "MBL-E34-010;MASTER;;" + rutCliente + ";IMPORTACION;2;200\n";
        Resp r = subir(tokens.get("DOC"), csv);
        assertThat(r.str("$.filasOk")).isEqualTo("1");
        assertThat(r.str("$.errores[0].campo")).isEqualTo("numeroPadre");
    }

    @Test
    @Order(6)
    void archivosInvalidosSeRechazanCompletos() throws Exception {
        Resp sinColumnas = subir(tokens.get("DOC"), "numero;tipo\nA1B;MASTER\n");
        assertThat(sinColumnas.status()).isEqualTo(422);
        assertThat(sinColumnas.str("$.codigo")).isEqualTo("RN_IMPORTACION_ARCHIVO");

        // Latin-1 (no UTF-8): «Importación» con tilde en ISO-8859-1.
        byte[] latin1 = (ENC + "MBL-E34-020;MASTER;;" + rutCliente + ";Importaci\u00f3n;1;1\n")
                .getBytes(java.nio.charset.StandardCharsets.ISO_8859_1);
        Resp r = subir(tokens.get("DOC"), latin1);
        assertThat(r.status()).isEqualTo(422);
        assertThat(r.str("$.codigo")).isEqualTo("RN_IMPORTACION_ARCHIVO");

        assertThat(subir(tokens.get("DOC"), new byte[0]).status()).isIn(400, 422);
    }

    @Test
    @Order(7)
    void laImportacionQuedaAuditadaYAceptaComaDecimalYBomExcel() throws Exception {
        String csv = "\uFEFFnumero;tipo;numeroPadre;rutCliente;tipoOperacion;bultos;pesoKg;fechaArribo\r\n"
                + "MBL-E34-030;MASTER;;" + rutCliente + ";Exportación;3;250,75;30-11-2026\r\n";
        Resp r = subir(tokens.get("DOC"), csv);
        assertThat(r.status()).as(r.body()).isEqualTo(200);
        assertThat(r.str("$.filasOk")).isEqualTo("1");
        Integer n = jdbc.queryForObject("SELECT count(*) FROM auditoria WHERE accion = 'DOCUMENTOS_IMPORTADOS'", Integer.class);
        assertThat(n).isGreaterThanOrEqualTo(4);
    }
}
