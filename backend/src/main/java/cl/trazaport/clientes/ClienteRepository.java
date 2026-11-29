package cl.trazaport.clientes;

import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ClienteRepository extends JpaRepository<Cliente, UUID> {

    boolean existsByRut(String rut);

    boolean existsByRutAndIdNot(String rut, UUID id);

    /** patron ya viene en minúsculas y con comodines (nunca nulo, para evitar problemas de tipos en PostgreSQL). */
    @Query("""
            select c from Cliente c
            where (lower(c.razonSocial) like :patron or c.rut like :patron)
              and (:soloActivos = false or c.activo = true)
            """)
    Page<Cliente> buscar(@Param("patron") String patron, @Param("soloActivos") boolean soloActivos, Pageable pageable);
}
