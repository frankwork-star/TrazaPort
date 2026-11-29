package cl.trazaport.contenedores;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ContenedorRepository extends JpaRepository<Contenedor, UUID> {

    boolean existsByNumero(String numero);

    boolean existsByNumeroAndIdNot(String numero, UUID id);

    List<Contenedor> findByDocumentoIdIn(Collection<UUID> documentoIds);

    @Query("""
            select c from Contenedor c
            where c.numero like :patron
              and (:estado = '' or c.estado = :estado)
              and (:todosLosDocumentos = true or c.documentoId = :documentoId)
            """)
    Page<Contenedor> buscar(@Param("patron") String patron, @Param("estado") String estado,
            @Param("todosLosDocumentos") boolean todosLosDocumentos, @Param("documentoId") UUID documentoId,
            Pageable pageable);
}
