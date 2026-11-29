package cl.trazaport.documentos;

import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface DocumentoRepository extends JpaRepository<Documento, UUID> {

    boolean existsByNumero(String numero);

    boolean existsByNumeroAndIdNot(String numero, UUID id);

    List<Documento> findByDocumentoPadreIdOrderByNumero(UUID padreId);

    boolean existsByDocumentoPadreId(UUID padreId);

    /**
     * patron en mayúsculas con comodines; tipo y estado vacíos = todos; si todosLosClientes es falso
     * se filtra por clienteId (nunca se pasan parámetros nulos, para evitar problemas de tipos en PostgreSQL).
     */
    @Query("""
            select d from Documento d
            where d.numero like :patron
              and (:tipo = '' or d.tipo = :tipo)
              and (:estado = '' or d.estadoAduanero = :estado)
              and (:todosLosClientes = true or d.clienteId = :clienteId)
            """)
    Page<Documento> buscar(@Param("patron") String patron, @Param("tipo") String tipo,
            @Param("estado") String estado, @Param("todosLosClientes") boolean todosLosClientes,
            @Param("clienteId") UUID clienteId, Pageable pageable);
}
