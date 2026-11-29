package cl.trazaport.common.evento;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import cl.trazaport.common.audit.AuditoriaService;
import cl.trazaport.common.error.ReglaNegocioException;
import cl.trazaport.common.evento.EstadoPolicy.Dimension;
import org.junit.jupiter.api.Test;

class EstadoPolicyTest {

    private final AuditoriaService auditoria = mock(AuditoriaService.class);
    private final EstadoPolicy policy = new EstadoPolicy(auditoria);

    @Test
    void permiteLasTransicionesDeLaTabla() {
        policy.validar(Dimension.ADUANERO, "PENDIENTE_DESTINACION", "LIBERADA", "u1");
        policy.validar(Dimension.ADUANERO, "LIBERADA", "RETENIDA", "u1");
        policy.validar(Dimension.ADUANERO, "SOBRANTE_SIN_DOCUMENTO", "PENDIENTE_DESTINACION", "u1");
        policy.validar(Dimension.OPERATIVO, "ALMACENADA", "PREPARADA", "u1");
        policy.validar(Dimension.OPERATIVO, "PREPARADA", "DESPACHADA", "u1");
        verify(auditoria, never()).registrar(any(String.class), any(), any(), any(), any());
    }

    @Test
    void rechazaYAuditaLasQueNoEstanEnLaTabla() {
        assertThatThrownBy(() -> policy.validar(Dimension.OPERATIVO, "DESPACHADA", "ALMACENADA", "u1"))
                .isInstanceOfSatisfying(ReglaNegocioException.class,
                        e -> assertThat(e.getCodigo()).isEqualTo("RN_TRANSICION_INVALIDA"));
        verify(auditoria).registrar(eq("TRANSICION_INVALIDA"), eq("unidad"), eq("u1"), any(), any());
    }

    @Test
    void sobranteNoPuedeLiberarseDirectamente() {
        assertThatThrownBy(() -> policy.validar(Dimension.ADUANERO, "SOBRANTE_SIN_DOCUMENTO", "LIBERADA", "u1"))
                .isInstanceOf(ReglaNegocioException.class);
    }

    @Test
    void elEstadoFisicoSoloCambiaPorIncidencia() {
        policy.validarFisico("SIN_DANOS", "DANADO", true, "u1");
        assertThatThrownBy(() -> policy.validarFisico("SIN_DANOS", "DANADO", false, "u1"))
                .isInstanceOf(ReglaNegocioException.class);
        assertThatThrownBy(() -> policy.validar(Dimension.FISICO, "SIN_DANOS", "DANADO", "u1"))
                .isInstanceOf(ReglaNegocioException.class);
    }
}
