package cl.trazaport.recepciones;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RecepcionRepository extends JpaRepository<Recepcion, UUID> {

    Optional<Recepcion> findByIdempotencyKey(String idempotencyKey);

    @Query("""
            select r from Recepcion r
            where r.fechaHoraEvento >= :desde and r.fechaHoraEvento < :hasta
              and (:todos = true or r.documentoId = :documentoId)
            order by r.fechaHoraEvento desc
            """)
    Page<Recepcion> buscar(@Param("desde") Instant desde, @Param("hasta") Instant hasta,
            @Param("todos") boolean todos, @Param("documentoId") UUID documentoId, Pageable pageable);
}
