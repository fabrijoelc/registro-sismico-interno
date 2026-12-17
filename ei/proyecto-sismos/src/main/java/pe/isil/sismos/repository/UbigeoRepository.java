package pe.isil.sismos.repository;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import pe.isil.sismos.dto.Opcion;
import pe.isil.sismos.model.EstadoMaestro;
import pe.isil.sismos.model.Ubigeo;

public interface UbigeoRepository extends JpaRepository<Ubigeo, Long>, JpaSpecificationExecutor<Ubigeo> {

    Optional<Ubigeo> findByCodigo(String codigo);

    @Query("select new pe.isil.sismos.dto.Opcion(substring(u.codigo, 1, 2), u.departamento) from Ubigeo u "
            + "group by substring(u.codigo, 1, 2), u.departamento order by u.departamento")
    List<Opcion> departamentos();

    @Query("select new pe.isil.sismos.dto.Opcion(substring(u.codigo, 1, 2), u.departamento) from Ubigeo u "
            + "where u.estado = pe.isil.sismos.model.EstadoMaestro.ACTIVO "
            + "group by substring(u.codigo, 1, 2), u.departamento order by u.departamento")
    List<Opcion> departamentosActivos();

    @Query("select new pe.isil.sismos.dto.Opcion(substring(u.codigo, 1, 4), u.provincia) from Ubigeo u "
            + "where u.codigo like concat(:dep, '%') "
            + "group by substring(u.codigo, 1, 4), u.provincia order by u.provincia")
    List<Opcion> provincias(@Param("dep") String dep);

    @Query("select new pe.isil.sismos.dto.Opcion(substring(u.codigo, 1, 4), u.provincia) from Ubigeo u "
            + "where u.estado = pe.isil.sismos.model.EstadoMaestro.ACTIVO and u.codigo like concat(:dep, '%') "
            + "group by substring(u.codigo, 1, 4), u.provincia order by u.provincia")
    List<Opcion> provinciasActivas(@Param("dep") String dep);

    List<Ubigeo> findByCodigoStartingWithAndEstadoOrderByNombreAsc(String prefijo, EstadoMaestro estado);

    @Query("select count(distinct substring(u.codigo, 1, 2)) from Ubigeo u")
    long contarDepartamentos();

    @Query("select count(distinct substring(u.codigo, 1, 4)) from Ubigeo u")
    long contarProvincias();

    long countByEstado(EstadoMaestro estado);

    long countByNotaIsNotNull();
}
