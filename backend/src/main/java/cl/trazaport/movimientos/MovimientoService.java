package cl.trazaport.movimientos;

import java.time.Clock;
import java.util.UUID;

import cl.trazaport.auth.UsuarioAutenticado;
import cl.trazaport.common.error.ReglaNegocioException;
import cl.trazaport.common.evento.EventoService;
import cl.trazaport.common.evento.EventoService.NuevoEvento;
import cl.trazaport.inventario.ConsultaInventarioService;
import cl.trazaport.inventario.UnidadDto;
import cl.trazaport.inventario.UnidadLogistica;
import cl.trazaport.inventario.UnidadRepository;
import cl.trazaport.inventario.Permanencia;
import cl.trazaport.ubicaciones.Ubicacion;
import cl.trazaport.ubicaciones.UbicacionRepository;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * T-051: ubicar o reubicar una unidad. RN-07 (ubicación activa, con capacidad y zona compatible) y RN-08
 * (no se mueve lo PREPARADO ni lo DESPACHADO; version distinta = 409). Todo o nada: sin noRollbackFor.
 */
@Service
public class MovimientoService {

    private final UnidadRepository unidades;
    private final UbicacionRepository ubicaciones;
    private final ConsultaInventarioService consulta;
    private final EventoService eventos;
    private final JdbcTemplate jdbc;
    private final Clock clock;

    public MovimientoService(UnidadRepository unidades, UbicacionRepository ubicaciones,
            ConsultaInventarioService consulta, EventoService eventos, JdbcTemplate jdbc, Clock clock) {
        this.unidades = unidades;
        this.ubicaciones = ubicaciones;
        this.consulta = consulta;
        this.eventos = eventos;
        this.jdbc = jdbc;
        this.clock = clock;
    }

    @Transactional
    public UnidadDto mover(MovimientoSolicitud s, UsuarioAutenticado actor) {
        UnidadLogistica u = resolver(s, actor);

        if ("PREPARADA".equals(u.getEstadoOperativo()) || "DESPACHADA".equals(u.getEstadoOperativo())) {
            throw new ReglaNegocioException("RN_MOVIMIENTO_ESTADO",
                    "No se puede mover una unidad " + u.getEstadoOperativo().toLowerCase() + ".");
        }
        if (u.getVersion() != s.version()) {
            throw conflicto();
        }
        if (s.ubicacionDestinoId().equals(u.getUbicacionId())) {
            throw new ReglaNegocioException("RN_MOVIMIENTO_MISMA_UBICACION", "La unidad ya está en esa ubicación.");
        }

        // Se bloquea la ubicación: dos movimientos al último lugar libre no pueden pasar a la vez.
        jdbc.query("SELECT id FROM ubicaciones WHERE id = ? FOR UPDATE", (rs, i) -> rs.getString(1),
                s.ubicacionDestinoId());
        Ubicacion destino = ubicaciones.findById(s.ubicacionDestinoId()).orElseThrow(() -> new ReglaNegocioException(
                "RN_NO_ENCONTRADO", "La ubicación no existe.", HttpStatus.NOT_FOUND));
        validarUbicacion(u, destino);

        UUID origen = u.getUbicacionId();
        u.setUbicacionId(destino.getId());
        try {
            unidades.saveAndFlush(u);
        } catch (OptimisticLockingFailureException e) {
            throw conflicto();
        }
        eventos.registrar(new NuevoEvento(u.getId(), origen == null ? "UBICACION" : "REUBICACION", origen,
                destino.getId(), actor.id(), blankANull(s.equipo()), null, blankANull(s.observaciones()), "EN_LINEA",
                clock.instant()));
        return consulta.obtener(u.getId(), actor);
    }

    /** RN-07. */
    void validarUbicacion(UnidadLogistica u, Ubicacion destino) {
        if (!destino.isActiva()) {
            throw new ReglaNegocioException("RN_UBICACION_INACTIVA", "La ubicación " + destino.getCodigo() + " está inactiva.");
        }
        String zona = destino.getTipoZona();
        if ("RETENIDA".equals(u.getEstadoAduanero()) && !("RETENIDA".equals(zona) || "INSPECCION".equals(zona))) {
            throw new ReglaNegocioException("RN_UBICACION_ZONA",
                    "Una unidad retenida solo puede ir a zona RETENIDA o INSPECCION.");
        }
        if ("SUBASTA".equals(zona)
                && !Permanencia.vencida(u.getFechaLimiteDeposito(), consulta.hoy())) {
            throw new ReglaNegocioException("RN_UBICACION_ZONA",
                    "A la zona SUBASTA solo van unidades con el plazo de depósito vencido.");
        }
        long ocupadas = unidades.ocupacion(destino.getId(), u.getId());
        if (ocupadas >= destino.getCapacidad()) {
            throw new ReglaNegocioException("RN_UBICACION_CAPACIDAD",
                    "La ubicación " + destino.getCodigo() + " está llena (" + ocupadas + "/" + destino.getCapacidad() + ").");
        }
    }

    private UnidadLogistica resolver(MovimientoSolicitud s, UsuarioAutenticado actor) {
        if (s.unidadId() != null) {
            return consulta.cargarParaMover(s.unidadId(), actor);
        }
        if (s.codigo() == null || s.codigo().isBlank()) {
            throw new ReglaNegocioException("RN_MOVIMIENTO_UNIDAD", "Indica el código o el id de la unidad.");
        }
        return consulta.resolverPublico(s.codigo());
    }

    private static ReglaNegocioException conflicto() {
        return new ReglaNegocioException("RN_VERSION_CONFLICTO",
                "La unidad cambió desde que la consultaste. Vuelve a cargarla e inténtalo de nuevo.",
                HttpStatus.CONFLICT);
    }

    private static String blankANull(String v) {
        return v == null || v.isBlank() ? null : v.trim();
    }
}
