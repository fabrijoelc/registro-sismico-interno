package pe.isil.sismos.config;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.time.ZoneId;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import pe.isil.sismos.model.RolUsuario;
import pe.isil.sismos.model.Usuario;
import pe.isil.sismos.repository.UsuarioRepository;

/**
 * Crea el administrador único la primera vez que arranca la aplicación y, si se configuró,
 * una cuenta de Operador para demostrar el acceso denegado por rol. No modifica cuentas existentes.
 */
@Component
public class UsuarioInicial implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(UsuarioInicial.class);
    private static final String ALFABETO = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnpqrstuvwxyz23456789";

    private final UsuarioRepository usuarios;
    private final PasswordEncoder encoder;
    private final String adminUsuario;
    private final String adminNombre;
    private final String adminPassword;
    private final String operadorUsuario;
    private final String operadorNombre;
    private final String operadorPassword;
    private final String lectorUsuario;
    private final String lectorPassword;

    public UsuarioInicial(UsuarioRepository usuarios, PasswordEncoder encoder,
                          @Value("${sismos.seguridad.admin-usuario:admin}") String adminUsuario,
                          @Value("${sismos.seguridad.admin-nombre:Administrador del sistema}") String adminNombre,
                          @Value("${sismos.seguridad.admin-password:}") String adminPassword,
                          @Value("${sismos.seguridad.operador-usuario:operador}") String operadorUsuario,
                          @Value("${sismos.seguridad.operador-nombre:Operador de turno}") String operadorNombre,
                          @Value("${sismos.seguridad.operador-password:}") String operadorPassword,
                          @Value("${sismos.seguridad.lector-usuario:lector}") String lectorUsuario,
                          @Value("${sismos.seguridad.lector-password:}") String lectorPassword) {
        this.usuarios = usuarios;
        this.encoder = encoder;
        this.adminUsuario = adminUsuario.trim().toLowerCase();
        this.adminNombre = adminNombre;
        this.adminPassword = adminPassword;
        this.operadorUsuario = operadorUsuario.trim().toLowerCase();
        this.operadorNombre = operadorNombre;
        this.operadorPassword = operadorPassword;
        this.lectorUsuario = lectorUsuario.trim().toLowerCase(java.util.Locale.ROOT);
        this.lectorPassword = lectorPassword;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (usuarios.countByRol(RolUsuario.ADMIN) == 0) {
            boolean generada = adminPassword.isBlank();
            String clave = generada ? generar() : adminPassword;
            crear(adminUsuario, adminNombre, clave, RolUsuario.ADMIN);
            if (generada) {
                log.warn("Administrador único '{}' creado con la contraseña temporal: {}  (define ADMIN_PASSWORD para fijarla).", adminUsuario, clave);
            } else {
                log.info("Administrador único '{}' creado; la contraseña se guardó como hash BCrypt.", adminUsuario);
            }
        }
        if (!operadorPassword.isBlank() && !usuarios.existsByUsernameIgnoreCase(operadorUsuario)) {
            crear(operadorUsuario, operadorNombre, operadorPassword, RolUsuario.OPERADOR);
            log.info("Cuenta de Operador '{}' creada para demostrar permisos por rol.", operadorUsuario);
        }
        if (!lectorPassword.isBlank() && !usuarios.existsByUsernameIgnoreCase(lectorUsuario)) {
            crear(lectorUsuario, "Usuario de consulta", lectorPassword, RolUsuario.LECTOR);
            log.info("Cuenta de Lector '{}' creada; puede consultar pero no modificar información.", lectorUsuario);
        }
    }

    private void crear(String username, String nombre, String clave, RolUsuario rol) {
        if (!username.matches("[a-z0-9._-]{4,30}") || clave.length() < 8
                || clave.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72) {
            throw new IllegalArgumentException("Revisa las cuentas iniciales: usuario de 4 a 30 caracteres y contraseña de al menos 8 caracteres, máximo 72 bytes UTF-8.");
        }
        Usuario u = new Usuario();
        u.setUsername(username);
        u.setNombre(nombre);
        u.setPasswordHash(encoder.encode(clave));
        u.setRol(rol);
        u.setActivo(true);
        u.setFechaCreacion(LocalDateTime.now(ZoneId.of("America/Lima")));
        usuarios.save(u);
    }

    private static String generar() {
        SecureRandom random = new SecureRandom();
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 14; i++) {
            sb.append(ALFABETO.charAt(random.nextInt(ALFABETO.length())));
        }
        return sb.append('#').append(random.nextInt(10)).toString();
    }
}
