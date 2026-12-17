package pe.isil.sismos.repository;

import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import pe.isil.sismos.model.Estacion;
import pe.isil.sismos.model.EstadoMaestro;

public interface EstacionRepository extends JpaRepository<Estacion, Long> {
    @Override
    @EntityGraph(attributePaths = "ubigeo")
    Optional<Estacion> findById(Long id);

    Optional<Estacion> findByCodigo(String codigo);

    @EntityGraph(attributePaths = "ubigeo")
    List<Estacion> findByEstadoOrderByNombreAscCodigoAsc(EstadoMaestro estado);

    boolean existsByUbigeoIdAndEstado(Long ubigeoId, EstadoMaestro estado);

    @EntityGraph(attributePaths = "ubigeo")
    @Query("select e from Estacion e where lower(e.codigo) like :patron or lower(e.nombre) like :patron")
    Page<Estacion> buscar(@Param("patron") String patron, Pageable pagina);
}
