package pe.isil.sismos.repository;

import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import pe.isil.sismos.dto.FilaDano;
import pe.isil.sismos.model.ReporteDano;

public interface ReporteDanoRepository extends JpaRepository<ReporteDano, Long> {

    @EntityGraph(attributePaths = {"tipoDano"})
    List<ReporteDano> findBySismoIdOrderByFechaRegistroDescIdDesc(Long id);

    boolean existsByTipoDanoId(Long id);

    boolean existsBySismoId(Long id);

    boolean existsBySismoIdAndTipoDanoIdAndCantidadAfectadaAndDescripcion(Long sismoId, Long tipoDanoId,
                                                                          Integer cantidadAfectada, String descripcion);

    /** Reportes de daño de los sismos que cumplen los mismos filtros del dashboard. */
    @Query("select new pe.isil.sismos.dto.FilaDano(s.id, t.sector) "
            + "from ReporteDano d join d.sismo s join d.tipoDano t join s.ubigeo u join s.tipoAlerta a "
            + "where s.activo = true and s.fechaHora >= :desde and s.fechaHora < :hasta "
            + "and u.codigo like concat(:dep, '%') and (:alerta is null or a.id = :alerta)")
    List<FilaDano> filasPanel(@Param("desde") LocalDateTime desde, @Param("hasta") LocalDateTime hasta,
                              @Param("dep") String dep, @Param("alerta") Long alerta);
}
