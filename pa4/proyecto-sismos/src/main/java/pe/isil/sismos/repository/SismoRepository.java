package pe.isil.sismos.repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import pe.isil.sismos.dto.FilaPanel;
import pe.isil.sismos.model.Sismo;

public interface SismoRepository extends JpaRepository<Sismo, Long>, JpaSpecificationExecutor<Sismo> {

    @EntityGraph(attributePaths = {"ubigeo", "tipoAlerta"})
    Optional<Sismo> findByIdAndActivoTrue(Long id);

    @EntityGraph(attributePaths = {"ubigeo", "tipoAlerta"})
    Optional<Sismo> findByIdAndActivoFalse(Long id);

    @EntityGraph(attributePaths = {"ubigeo", "tipoAlerta"})
    Optional<Sismo> findByCodigo(String codigo);

    /** Consulta paginada con filtros dinámicos; trae ubigeo y alerta en la misma consulta. */
    @Override
    @EntityGraph(attributePaths = {"ubigeo", "tipoAlerta"})
    Page<Sismo> findAll(Specification<Sismo> spec, Pageable pageable);

    @Override
    @EntityGraph(attributePaths = {"ubigeo", "tipoAlerta"})
    List<Sismo> findAll(Specification<Sismo> spec, Sort sort);

    boolean existsByUbigeoIdAndActivoTrue(Long id);

    boolean existsByTipoAlertaIdAndActivoTrue(Long id);

    long countByActivoTrue();

    /** Filas livianas para el dashboard: una por sismo activo dentro del periodo y filtros. */
    @Query("select new pe.isil.sismos.dto.FilaPanel(s.id, s.codigo, s.fechaHora, s.magnitud, s.estado, "
            + "u.codigo, u.departamento, a.nombre, a.color, a.prioridad) "
            + "from Sismo s join s.ubigeo u join s.tipoAlerta a "
            + "where s.activo = true and s.fechaHora >= :desde and s.fechaHora < :hasta "
            + "and u.codigo like concat(:dep, '%') and (:alerta is null or a.id = :alerta)")
    List<FilaPanel> filasPanel(@Param("desde") LocalDateTime desde, @Param("hasta") LocalDateTime hasta,
                               @Param("dep") String dep, @Param("alerta") Long alerta);

    @Query("select min(s.fechaHora) from Sismo s where s.activo = true")
    LocalDateTime primeraFecha();
}
