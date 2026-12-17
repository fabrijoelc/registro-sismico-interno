package pe.isil.sismos.service;

import java.time.LocalDateTime;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.isil.sismos.dto.UsuarioForm;
import pe.isil.sismos.model.AccionBitacora;
import pe.isil.sismos.model.RolUsuario;
import pe.isil.sismos.model.Usuario;
import pe.isil.sismos.repository.UsuarioRepository;

/**
 * Cuentas de acceso. Spring Security obtiene aquí el usuario y el hash BCrypt para autenticar.
 * Regla PA4: existe un único administrador; las cuentas nuevas son de Operador o Lector.
 */
@Service
@Transactional(readOnly = true)
public class UsuarioService implements UserDetailsService {
    private final UsuarioRepository usuarios;
    private final PasswordEncoder encoder;
    private final Validacion validacion;
    private final BitacoraService bitacora;

    public UsuarioService(UsuarioRepository usuarios, PasswordEncoder encoder, Validacion validacion, BitacoraService bitacora) {
        this.usuarios = usuarios;
        this.encoder = encoder;
        this.validacion = validacion;
        this.bitacora = bitacora;
    }

    @Override
    public UserDetails loadUserByUsername(String username) {
        Usuario u = usuarios.findByUsernameIgnoreCase(Validacion.limpiar(username))
                .orElseThrow(() -> new UsernameNotFoundException("Usuario no encontrado"));
        return User.withUsername(u.getUsername())
                .password(u.getPasswordHash())
                .roles(u.getRol().name())
                .disabled(!u.isActivo())
                .build();
    }

    @Transactional
    public void registrarAcceso(String username) {
        usuarios.findByUsernameIgnoreCase(username).ifPresent(u -> u.setUltimoAcceso(LocalDateTime.now(SismoService.LIMA)));
    }

    public String nombreVisible(String username) {
        return usuarios.findByUsernameIgnoreCase(username).map(Usuario::getNombre).orElse(username);
    }

    @PreAuthorize("hasRole('ADMIN')")
    public List<Usuario> listar() {
        return usuarios.findAllByOrderByRolAscUsernameAsc();
    }

    @PreAuthorize("hasRole('ADMIN')")
    public Usuario obtener(Long id) {
        return usuarios.findById(id).orElseThrow(() -> new NoEncontradoException("La cuenta solicitada no existe."));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public Usuario crear(UsuarioForm form) {
        form.setUsername(Validacion.limpiar(form.getUsername()).toLowerCase(Locale.ROOT));
        form.setNombre(Validacion.limpiar(form.getNombre()).replaceAll("\\s+", " "));
        validacion.comprobar(form);
        if (usuarios.existsByUsernameIgnoreCase(form.getUsername())) {
            throw new ReglaNegocioException("username", "Ese usuario ya existe. Elige otro identificador.");
        }
        String clave = form.getPassword();
        if (clave.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ReglaNegocioException("password", "La contraseña es demasiado larga en UTF-8. Usa hasta 72 bytes para BCrypt.");
        }
        if (!clave.matches(".*[A-Za-zÁÉÍÓÚáéíóúÑñ].*") || !clave.matches(".*\\d.*")) {
            throw new ReglaNegocioException("password", "La contraseña debe combinar letras y números.");
        }
        if (clave.toLowerCase(Locale.ROOT).contains(form.getUsername())) {
            throw new ReglaNegocioException("password", "La contraseña no debe contener el nombre de usuario.");
        }
        if (!clave.equals(form.getConfirmacion())) {
            throw new ReglaNegocioException("confirmacion", "La confirmación no coincide con la contraseña.");
        }
        Usuario u = new Usuario();
        u.setUsername(form.getUsername());
        u.setNombre(form.getNombre());
        u.setPasswordHash(encoder.encode(clave));
        u.setRol(RolUsuario.valueOf(form.getRol()));
        u.setActivo(true);
        u.setFechaCreacion(LocalDateTime.now(SismoService.LIMA));
        Usuario guardado = usuarios.saveAndFlush(u);
        bitacora.registrar(AccionBitacora.ALTA, "USUARIO", guardado.getUsername(), "Cuenta de " + guardado.getRol().getEtiqueta() + " creada; contraseña guardada como hash BCrypt.");
        return guardado;
    }

    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public Usuario cambiarEstado(Long id) {
        Usuario u = obtener(id);
        if (u.isAdministrador()) {
            throw new ReglaNegocioException("El administrador único no puede desactivarse: el sistema quedaría sin quien ejecute las acciones administrativas.");
        }
        u.setActivo(!u.isActivo());
        Usuario guardado = usuarios.saveAndFlush(u);
        bitacora.registrar(AccionBitacora.CAMBIO_ESTADO, "USUARIO", u.getUsername(), u.isActivo() ? "Cuenta activada" : "Cuenta desactivada: no podrá iniciar sesión");
        return guardado;
    }
}
