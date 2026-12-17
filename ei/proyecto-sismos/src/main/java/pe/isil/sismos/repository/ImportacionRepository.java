package pe.isil.sismos.repository;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import pe.isil.sismos.model.Importacion;
import pe.isil.sismos.model.TipoImportacion;

public interface ImportacionRepository extends JpaRepository<Importacion, Long> {

    List<Importacion> findTop12ByOrderByFechaDescIdDesc();

    Optional<Importacion> findFirstByTipoOrderByFechaDescIdDesc(TipoImportacion tipo);
}
