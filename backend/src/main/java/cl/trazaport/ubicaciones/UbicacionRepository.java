package cl.trazaport.ubicaciones;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UbicacionRepository extends JpaRepository<Ubicacion, UUID> {

    boolean existsByCodigo(String codigo);

    boolean existsByCodigoAndIdNot(String codigo, UUID id);

    @Query("select u.codigo from Ubicacion u where u.codigo in :codigos")
    List<String> codigosExistentes(@Param("codigos") Collection<String> codigos);

    /** patron en mayúsculas con comodines; tipoZona vacío = todas (sin parámetros nulos). */
    @Query("""
            select u from Ubicacion u
            where u.codigo like :patron
              and (:tipoZona = '' or u.tipoZona = :tipoZona)
              and (:soloActivas = false or u.activa = true)
            """)
    Page<Ubicacion> buscar(@Param("patron") String patron, @Param("tipoZona") String tipoZona,
            @Param("soloActivas") boolean soloActivas, Pageable pageable);
}
