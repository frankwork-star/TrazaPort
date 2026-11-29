package cl.trazaport.incidencias;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface IncidenciaRepository extends JpaRepository<Incidencia, UUID> {

    List<Incidencia> findByRecepcionIdOrderByCreadoEn(UUID recepcionId);
}
