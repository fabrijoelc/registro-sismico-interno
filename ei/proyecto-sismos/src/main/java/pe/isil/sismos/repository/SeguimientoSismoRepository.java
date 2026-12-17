package pe.isil.sismos.repository;

import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import pe.isil.sismos.model.SeguimientoSismo;

public interface SeguimientoSismoRepository extends JpaRepository<SeguimientoSismo, Long> {
    List<SeguimientoSismo> findBySismoIdOrderByFechaDescIdDesc(Long sismoId);

    /** Actividad reciente de seguimiento de todos los sismos activos, con el sismo en la misma consulta. */
    @EntityGraph(attributePaths = {"sismo", "sismo.ubigeo"})
    @Query("select g from SeguimientoSismo g where g.sismo.activo = true order by g.fecha desc, g.id desc")
    List<SeguimientoSismo> recientes(Pageable pagina);

    long countByFechaGreaterThanEqual(LocalDateTime desde);

    /** Cambios de estado (no solo notas) registrados desde un momento dado. */
    @Query("select count(g) from SeguimientoSismo g where g.fecha >= :desde and g.estadoAnterior is not null "
            + "and g.estadoAnterior <> g.estado")
    long cambiosDesde(@Param("desde") LocalDateTime desde);
}
