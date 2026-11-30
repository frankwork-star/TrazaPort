package cl.trazaport.despachos;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface DespachoRepository extends JpaRepository<Despacho, UUID> {

    Optional<Despacho> findByIdempotencyKey(String clave);

    /** Estado vacío = todos. Filtro por cliente con bandera + valor centinela (sin parámetros nulos). */
    @Query("""
            select d from Despacho d
            where (:estado = '' or d.estado = :estado)
              and (:todos = true or d.clienteId = :clienteId)
            order by d.creadoEn desc
            """)
    Page<Despacho> buscar(@Param("estado") String estado, @Param("todos") boolean todos,
            @Param("clienteId") UUID clienteId, Pageable pageable);
}
