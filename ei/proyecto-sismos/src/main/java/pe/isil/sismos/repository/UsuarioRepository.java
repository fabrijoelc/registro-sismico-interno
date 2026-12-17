package pe.isil.sismos.repository;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import pe.isil.sismos.model.RolUsuario;
import pe.isil.sismos.model.Usuario;

public interface UsuarioRepository extends JpaRepository<Usuario, Long> {

    Optional<Usuario> findByUsernameIgnoreCase(String username);

    boolean existsByUsernameIgnoreCase(String username);

    long countByRol(RolUsuario rol);

    List<Usuario> findAllByOrderByRolAscUsernameAsc();
}
