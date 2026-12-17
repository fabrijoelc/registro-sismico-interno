package pe.isil.sismos.repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import pe.isil.sismos.dto.FilaPanel;
import pe.isil.sismos.model.Sismo;

public interface SismoRepository extends JpaRepository<Sismo, Long>, JpaSpecificationExecutor<Sismo> {

    @EntityGraph(attributePaths = {"ubigeo", "tipoAlerta", "estacion"})
    Optional<Sismo> findByIdAndActivoTrue(Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from Sismo s where s.id = :id and s.activo = true")
    Optional<Sismo> buscarActivoParaActualizar(@Param("id") Long id);

    @EntityGraph(attributePaths = {"ubigeo", "tipoAlerta"})
    Page<Sismo> findByEstacionIdAndActivoTrue(Long estacionId, Pageable pageable);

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

    /** Filas de los reportes gráficos: mismos filtros del panel, con profundidad, canal y estación. */
    @Query("select new pe.isil.sismos.dto.FilaReporte(s.id, s.codigo, s.fechaHora, s.fechaRegistro, s.magnitud, "
            + "s.profundidadKm, s.estado, s.canal, u.codigo, u.departamento, a.nombre, a.color, a.prioridad, e.codigo, e.nombre) "
            + "from Sismo s join s.ubigeo u join s.tipoAlerta a left join s.estacion e "
            + "where s.activo = true and s.fechaHora >= :desde and s.fechaHora < :hasta "
            + "and u.codigo like concat(:dep, '%') and (:alerta is null or a.id = :alerta)")
    List<pe.isil.sismos.dto.FilaReporte> filasReporte(@Param("desde") LocalDateTime desde, @Param("hasta") LocalDateTime hasta,
                                                       @Param("dep") String dep, @Param("alerta") Long alerta);

    /** Momentos de registro (fecha de creación, no del evento) dentro del periodo, para la actividad diaria. */
    @Query("select s.fechaRegistro from Sismo s join s.ubigeo u join s.tipoAlerta a "
            + "where s.activo = true and s.fechaRegistro >= :desde and s.fechaRegistro < :hasta "
            + "and u.codigo like concat(:dep, '%') and (:alerta is null or a.id = :alerta)")
    List<LocalDateTime> fechasRegistro(@Param("desde") LocalDateTime desde, @Param("hasta") LocalDateTime hasta,
                                       @Param("dep") String dep, @Param("alerta") Long alerta);

    /** Cola de seguimiento: sismos activos en los estados indicados, del más antiguo al más reciente. */
    @EntityGraph(attributePaths = {"ubigeo", "tipoAlerta", "estacion"})
    Page<Sismo> findByActivoTrueAndEstadoIn(java.util.Collection<pe.isil.sismos.model.EstadoSismo> estados, Pageable pageable);

    long countByActivoTrueAndEstado(pe.isil.sismos.model.EstadoSismo estado);

    long countByActivoTrueAndEstadoAndFechaHoraBefore(pe.isil.sismos.model.EstadoSismo estado, LocalDateTime limite);

    @Query("select min(s.fechaHora) from Sismo s where s.activo = true")
    LocalDateTime primeraFecha();
}
