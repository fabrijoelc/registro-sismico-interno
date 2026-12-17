package pe.isil.sismos.config;

import java.util.Optional;
import java.util.stream.Collectors;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.access.AccessDeniedHandlerImpl;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.security.web.authentication.SavedRequestAwareAuthenticationSuccessHandler;
import org.springframework.security.web.csrf.CsrfException;
import org.springframework.security.web.authentication.AnonymousAuthenticationFilter;
import pe.isil.sismos.repository.UsuarioRepository;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter;
import pe.isil.sismos.model.AccionBitacora;
import pe.isil.sismos.service.BitacoraService;
import pe.isil.sismos.service.UsuarioActual;
import pe.isil.sismos.service.UsuarioService;

/**
 * Seguridad del registro sísmico:
 * - Autenticación con formulario propio y contraseñas BCrypt (UsuarioService + PasswordEncoder).
 * - Solo el administrador único importa, modifica catálogos, administra usuarios y realiza bajas.
 * - Operador registra sismos y daños; Lector únicamente consulta. La bitácora es administrativa.
 * - Toda ruta interna exige sesión; los formularios POST exigen token CSRF.
 * - Defensa en profundidad: los servicios administrativos también usan @PreAuthorize.
 */
@Configuration
@EnableMethodSecurity
public class SeguridadConfig {

    @Bean
    public SecurityFilterChain filtros(HttpSecurity http, BitacoraService bitacora, UsuarioService usuarios, UsuarioRepository cuentas) throws Exception {
        http
                .addFilterAfter(new CuentaActivaFilter(cuentas), AnonymousAuthenticationFilter.class)
                .authorizeHttpRequests(a -> a
                        .requestMatchers("/css/**", "/js/**", "/img/**", "/favicon.svg", "/login", "/error", "/acceso-denegado").permitAll()
                        .requestMatchers("/importaciones/**", "/usuarios/**", "/bitacora/**", "/sismos/archivo/**").hasRole("ADMIN")
                        .requestMatchers("/sismos/*/baja", "/sismos/*/restaurar").hasRole("ADMIN")
                        .requestMatchers("/catalogos/*/nuevo", "/catalogos/*/*/editar", "/catalogos/*/*/estado").hasRole("ADMIN")
                        .requestMatchers("/estaciones/nuevo", "/estaciones/*/editar", "/estaciones/*/estado").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.POST, "/estaciones/**").hasRole("ADMIN")
                        .requestMatchers("/sismos/nuevo", "/sismos/*/editar", "/sismos/*/danos/nuevo").hasAnyRole("ADMIN", "OPERADOR")
                        .requestMatchers(HttpMethod.POST, "/sismos/**").hasAnyRole("ADMIN", "OPERADOR")
                        .anyRequest().authenticated())
                .formLogin(f -> f
                        .loginPage("/login")
                        .loginProcessingUrl("/login")
                        .successHandler(exito(bitacora, usuarios))
                        .failureHandler(fallo(bitacora))
                        .permitAll())
                .logout(l -> l
                        .logoutUrl("/logout")
                        .addLogoutHandler((request, response, auth) -> {
                            if (auth != null) {
                                bitacora.registrarAparte(auth.getName(), AccionBitacora.CIERRE_SESION, "SESION", auth.getName(), null);
                            }
                        })
                        .logoutSuccessUrl("/login?salida")
                        .permitAll())
                .exceptionHandling(e -> e.accessDeniedHandler(denegado(bitacora)))
                .headers(h -> h
                        .contentSecurityPolicy(c -> c.policyDirectives("default-src 'self'; script-src 'self'; "
                                + "style-src 'self' 'unsafe-inline'; img-src 'self' data:; object-src 'none'; "
                                + "base-uri 'self'; form-action 'self'; frame-ancestors 'none'"))
                        .referrerPolicy(r -> r.policy(ReferrerPolicyHeaderWriter.ReferrerPolicy.STRICT_ORIGIN_WHEN_CROSS_ORIGIN)));
        return http.build();
    }

    private AuthenticationSuccessHandler exito(BitacoraService bitacora, UsuarioService usuarios) {
        SavedRequestAwareAuthenticationSuccessHandler destino = new SavedRequestAwareAuthenticationSuccessHandler();
        destino.setDefaultTargetUrl("/panel");
        return (request, response, auth) -> {
            usuarios.registrarAcceso(auth.getName());
            bitacora.registrarAparte(auth.getName(), AccionBitacora.INICIO_SESION, "SESION", auth.getName(), "Rol " + roles(auth));
            destino.onAuthenticationSuccess(request, response, auth);
        };
    }

    /** Mismo mensaje para usuario inexistente, clave errada o cuenta inactiva; la bitácora guarda el motivo real. */
    private AuthenticationFailureHandler fallo(BitacoraService bitacora) {
        return (request, response, ex) -> {
            String usuario = Optional.ofNullable(request.getParameter("username")).map(String::trim)
                    .filter(s -> !s.isEmpty()).map(s -> s.length() > 30 ? s.substring(0, 30) : s).orElse("(vacío)");
            String motivo = ex instanceof org.springframework.security.authentication.DisabledException
                    ? "Cuenta desactivada" : "Credenciales no válidas";
            bitacora.registrarAparte(usuario, AccionBitacora.SESION_FALLIDA, "SESION", usuario, motivo);
            response.sendRedirect(request.getContextPath() + "/login?error");
        };
    }

    private AccessDeniedHandler denegado(BitacoraService bitacora) {
        AccessDeniedHandlerImpl pagina = new AccessDeniedHandlerImpl();
        pagina.setErrorPage("/acceso-denegado");
        return (request, response, ex) -> {
            boolean csrf = ex instanceof CsrfException;
            String ruta = request.getMethod() + " " + request.getRequestURI().substring(request.getContextPath().length());
            bitacora.registrarAparte(UsuarioActual.nombre(), AccionBitacora.ACCESO_DENEGADO, csrf ? "CSRF" : "RUTA",
                    ruta.length() > 60 ? ruta.substring(0, 60) : ruta,
                    csrf ? "Formulario sin token CSRF válido" : "El rol no tiene privilegio para esta acción");
            request.setAttribute("motivoDenegado", csrf ? "csrf" : "rol");
            request.setAttribute("rutaDenegada", ruta);
            pagina.handle(request, response, ex);
        };
    }

    private static String roles(Authentication auth) {
        return auth.getAuthorities().stream().map(GrantedAuthority::getAuthority)
                .map(r -> r.replace("ROLE_", "")).collect(Collectors.joining(", "));
    }
}
