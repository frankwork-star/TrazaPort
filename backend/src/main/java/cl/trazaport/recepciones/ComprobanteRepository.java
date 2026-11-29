package cl.trazaport.recepciones;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ComprobanteRepository extends JpaRepository<ComprobanteRecepcion, UUID> {

    List<ComprobanteRecepcion> findByRecepcionIdOrderByVersionDesc(UUID recepcionId);

    List<ComprobanteRecepcion> findByRecepcionIdIn(java.util.Collection<UUID> recepcionIds);
}
