package pe.isil.sismos.repository;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import pe.isil.sismos.model.AccionBitacora;
import pe.isil.sismos.model.Bitacora;

public interface BitacoraRepository extends JpaRepository<Bitacora, Long>, JpaSpecificationExecutor<Bitacora> {

    @Query("select distinct b.usuario from Bitacora b order by b.usuario")
    List<String> usuarios();

    long countByAccion(AccionBitacora accion);
}
