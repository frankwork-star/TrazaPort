package cl.trazaport.reportes;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.util.List;

import cl.trazaport.common.error.ReglaNegocioException;
import org.junit.jupiter.api.Test;

class CsvTest {

    @Test
    void generaBomSeparadorPuntoYComaYFinDeLineaCrlf() {
        String csv = Csv.generar(List.of("A", "B"), List.of(List.of("x", 3)));
        assertThat(csv).isEqualTo("﻿A;B\r\nx;3\r\n");
    }

    @Test
    void escapaComillasSeparadoresYSaltosDeLinea() {
        assertThat(Csv.celda("a;b")).isEqualTo("\"a;b\"");
        assertThat(Csv.celda("dijo \"hola\"")).isEqualTo("\"dijo \"\"hola\"\"\"");
        assertThat(Csv.celda("l1\nl2")).isEqualTo("\"l1\nl2\"");
        assertThat(Csv.celda(null)).isEmpty();
    }

    @Test
    void neutralizaInyeccionDeFormulasEnTextos() {
        assertThat(Csv.celda("=HYPERLINK(\"http://x\")")).startsWith("\"'=");
        assertThat(Csv.celda("+cmd")).isEqualTo("'+cmd");
        assertThat(Csv.celda("-1+2")).isEqualTo("'-1+2");
        assertThat(Csv.celda("@SUM(A1)")).isEqualTo("'@SUM(A1)");
    }

    @Test
    void losNumerosNegativosNoSeAlteran() {
        assertThat(Csv.celda(-5)).isEqualTo("-5");
        assertThat(Csv.celda(new java.math.BigDecimal("-1.50"))).isEqualTo("-1.50");
    }

    @Test
    void detectaLaPeticionDeCsvPorAccept() {
        assertThat(InformeController.pideCsv("text/csv")).isTrue();
        assertThat(InformeController.pideCsv("text/csv, */*;q=0.1")).isTrue();
        assertThat(InformeController.pideCsv("application/json")).isFalse();
        assertThat(InformeController.pideCsv(null)).isFalse();
    }

    @Test
    void unRangoInvertidoSeRechaza() {
        assertThatThrownBy(() -> InformeService.validarRango(LocalDate.of(2026, 5, 2), LocalDate.of(2026, 5, 1)))
                .isInstanceOf(ReglaNegocioException.class)
                .satisfies(e -> assertThat(((ReglaNegocioException) e).getCodigo()).isEqualTo("RN_REPORTE_RANGO"));
        InformeService.validarRango(null, LocalDate.of(2026, 5, 1));
        InformeService.validarRango(LocalDate.of(2026, 5, 1), LocalDate.of(2026, 5, 1));
    }
}
