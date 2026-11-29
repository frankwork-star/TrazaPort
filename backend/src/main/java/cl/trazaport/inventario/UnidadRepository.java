package cl.trazaport.inventario;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UnidadRepository extends JpaRepository<UnidadLogistica, UUID> {

    boolean existsByCodigoCorto(String codigoCorto);

    boolean existsByCodigoExterno(String codigoExterno);

    Optional<UnidadLogistica> findByCodigoCorto(String codigoCorto);

    Optional<UnidadLogistica> findByCodigoExterno(String codigoExterno);

    Optional<UnidadLogistica> findBySscc(String sscc);

    List<UnidadLogistica> findByRecepcionIdOrderByCodigoCorto(UUID recepcionId);

    List<UnidadLogistica> findByDocumentoId(UUID documentoId);

    @Query("select sum(u.bultos) from UnidadLogistica u where u.documentoId = :documentoId")
    Long bultosRecibidos(@Param("documentoId") UUID documentoId);

    @Query("select sum(u.pesoKg) from UnidadLogistica u where u.documentoId = :documentoId")
    BigDecimal pesoRecibido(@Param("documentoId") UUID documentoId);

    /** Unidades que ocupan un lugar en la ubicación (las despachadas ya no). */
    @Query("select count(u) from UnidadLogistica u where u.ubicacionId = :ubicacionId "
            + "and u.estadoOperativo <> 'DESPACHADA' and u.id <> :excepto")
    long ocupacion(@Param("ubicacionId") UUID ubicacionId, @Param("excepto") UUID excepto);

    /**
     * patron en mayúsculas con comodines. Los filtros opcionales usan bandera + valor centinela, nunca nulos.
     * Los estados vacíos significan "todos".
     */
    @Query("""
            select u from UnidadLogistica u
            where (upper(u.codigoCorto) like :patron or upper(coalesce(u.codigoExterno, '')) like :patron
                   or upper(u.descripcion) like :patron)
              and (:estadoOperativo = '' or u.estadoOperativo = :estadoOperativo)
              and (:estadoAduanero = '' or u.estadoAduanero = :estadoAduanero)
              and (:todosDocumentos = true or u.documentoId = :documentoId)
              and (:todosClientes = true or u.clienteId = :clienteId)
              and (:todasUbicaciones = true or u.ubicacionId = :ubicacionId)
            order by u.fechaRecepcion desc, u.codigoCorto
            """)
    Page<UnidadLogistica> buscar(@Param("patron") String patron, @Param("estadoOperativo") String estadoOperativo,
            @Param("estadoAduanero") String estadoAduanero, @Param("todosDocumentos") boolean todosDocumentos,
            @Param("documentoId") UUID documentoId, @Param("todosClientes") boolean todosClientes,
            @Param("clienteId") UUID clienteId, @Param("todasUbicaciones") boolean todasUbicaciones,
            @Param("ubicacionId") UUID ubicacionId, Pageable pageable);

    /** Unidades en depósito recibidas el día indicado o antes (para alertas de permanencia). */
    @Query("select u from UnidadLogistica u where u.estadoOperativo <> 'DESPACHADA' and u.fechaRecepcion <= :hasta "
            + "order by u.fechaRecepcion, u.codigoCorto")
    List<UnidadLogistica> enDepositoDesde(@Param("hasta") LocalDate hasta);
}
