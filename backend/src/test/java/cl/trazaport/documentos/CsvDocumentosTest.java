package cl.trazaport.documentos;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import cl.trazaport.documentos.CsvDocumentos.CeldaInvalida;
import org.junit.jupiter.api.Test;

class CsvDocumentosTest {

    private static final String ENC = "numero;tipo;numeroPadre;rutCliente;tipoOperacion;bultos;pesoKg;fechaArribo";

    private Map<String, Integer> idx(String encabezado) {
        List<String> faltantes = new ArrayList<>();
        Map<String, Integer> m = CsvDocumentos.indices(CsvDocumentos.parsear(encabezado).get(0), faltantes);
        assertThat(faltantes).isEmpty();
        return m;
    }

    @Test
    void detectaElSeparadorYQuitaElBom() {
        assertThat(CsvDocumentos.parsear("﻿a;b;c\n1;2;3").get(0)).containsExactly("a", "b", "c");
        assertThat(CsvDocumentos.parsear("a,b,c\n1,2,3").get(1)).containsExactly("1", "2", "3");
    }

    @Test
    void respetaComillasSeparadoresInternosYSaltosDeLinea() {
        var filas = CsvDocumentos.parsear("a;b\n\"x;y\";\"dijo \"\"hola\"\"\"\r\n\"l1\nl2\";z\n");
        assertThat(filas).hasSize(3);
        assertThat(filas.get(1)).containsExactly("x;y", "dijo \"hola\"");
        assertThat(filas.get(2)).containsExactly("l1\nl2", "z");
    }

    @Test
    void normalizaLosTitulosDeColumna() {
        assertThat(CsvDocumentos.claveColumna("RUT Cliente")).isEqualTo("rutcliente");
        assertThat(CsvDocumentos.claveColumna("Tipo_Operación")).isEqualTo("tipooperacion");
        assertThat(CsvDocumentos.claveColumna("peso (kg)")).isEqualTo("pesokg");
    }

    @Test
    void informaLasColumnasObligatoriasQueFaltan() {
        List<String> faltantes = new ArrayList<>();
        CsvDocumentos.indices(List.of("numero", "tipo"), faltantes);
        assertThat(faltantes).containsExactlyInAnyOrder("rutcliente", "tipooperacion", "bultos", "pesokg");
    }

    @Test
    void conviertaUnaFilaValidaConDecimalConComaYFechaChilena() {
        var f = CsvDocumentos.convertir(CsvDocumentos.parsear(ENC + "\nmbl-001;master;;76123456;importacion;4;395,5;15-06-2026").get(1),
                idx(ENC));
        assertThat(f.tipo()).isEqualTo("MASTER");
        assertThat(f.numeroPadre()).isNull();
        assertThat(f.pesoKg()).isEqualByComparingTo(new BigDecimal("395.5"));
        assertThat(f.fechaArribo()).isEqualTo(LocalDate.of(2026, 6, 15));
        assertThat(f.tipoOperacion()).isEqualTo("IMPORTACION");
    }

    private String campoDelError(String fila) {
        return catchThrowableOfType(CeldaInvalida.class, () -> CsvDocumentos.convertir(
                CsvDocumentos.parsear(ENC + "\n" + fila).get(1), idx(ENC))).campo();
    }

    private static <T extends Throwable> T catchThrowableOfType(Class<T> tipo, Runnable r) {
        try {
            r.run();
        } catch (Throwable t) {
            if (tipo.isInstance(t)) {
                return tipo.cast(t);
            }
            throw t;
        }
        throw new AssertionError("Se esperaba " + tipo.getSimpleName());
    }

    @Test
    void senialaElCampoQueFalla() {
        assertThat(campoDelError(";MASTER;;76;IMPORTACION;4;100;")).isEqualTo("numero");
        assertThat(campoDelError("A1B;OTRO;;76;IMPORTACION;4;100;")).isEqualTo("tipo");
        assertThat(campoDelError("A1B;HOUSE;;76;IMPORTACION;4;100;")).isEqualTo("numeroPadre");
        assertThat(campoDelError("A1B;MASTER;X;76;IMPORTACION;4;100;")).isEqualTo("numeroPadre");
        assertThat(campoDelError("A1B;MASTER;;76;IMPORTACION;cuatro;100;")).isEqualTo("bultos");
        assertThat(campoDelError("A1B;MASTER;;76;IMPORTACION;0;100;")).isEqualTo("bultos");
        assertThat(campoDelError("A1B;MASTER;;76;IMPORTACION;4;-5;")).isEqualTo("pesoKg");
        assertThat(campoDelError("A1B;MASTER;;76;IMPORTACION;4;0;")).isEqualTo("pesoKg");
        assertThat(campoDelError("A1B;MASTER;;76;IMPORTACION;4;1.234,5;")).isEqualTo("pesoKg");
        assertThat(campoDelError("A1B;MASTER;;76;IMPORTACION;4;100;ayer")).isEqualTo("fechaArribo");
        assertThat(campoDelError("A1B;MASTER;;;IMPORTACION;4;100;")).isEqualTo("rutCliente");
    }

    @Test
    void rechazaTextosMasLargosQueLaBase() {
        String largo = "x".repeat(31);
        assertThatThrownBy(() -> CsvDocumentos.convertir(
                CsvDocumentos.parsear(ENC + "\n" + largo + ";MASTER;;76;IMPORTACION;4;100;").get(1), idx(ENC)))
                .isInstanceOf(CeldaInvalida.class);
    }

    @Test
    void lasFilasVaciasSeDetectan() {
        assertThat(CsvDocumentos.vacia(List.of("", " ", ""))).isTrue();
        assertThat(CsvDocumentos.vacia(List.of("", "x"))).isFalse();
    }
}
