package cl.trazaport.inventario;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UnidadRepository extends JpaRepository<UnidadLogistica, UUID> {

    boolean existsByCodigoCorto(String codigoCorto);

    boolean existsByCodigoExterno(String codigoExterno);

    List<UnidadLogistica> findByRecepcionIdOrderByCodigoCorto(UUID recepcionId);

    List<UnidadLogistica> findByDocumentoId(UUID documentoId);

    @Query("select sum(u.bultos) from UnidadLogistica u where u.documentoId = :documentoId")
    Long bultosRecibidos(@Param("documentoId") UUID documentoId);

    @Query("select sum(u.pesoKg) from UnidadLogistica u where u.documentoId = :documentoId")
    BigDecimal pesoRecibido(@Param("documentoId") UUID documentoId);
}
