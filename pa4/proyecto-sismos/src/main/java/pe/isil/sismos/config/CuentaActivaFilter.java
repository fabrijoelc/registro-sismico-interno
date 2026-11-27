package pe.isil.sismos.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.web.filter.OncePerRequestFilter;
import pe.isil.sismos.repository.UsuarioRepository;

/** Revoca también las sesiones abiertas cuando el administrador desactiva una cuenta. */
public class CuentaActivaFilter extends OncePerRequestFilter {
    private final UsuarioRepository usuarios;
    private final SecurityContextLogoutHandler logout = new SecurityContextLogoutHandler();

    public CuentaActivaFilter(UsuarioRepository usuarios) { this.usuarios = usuarios; }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated() && !(auth instanceof AnonymousAuthenticationToken)
                && !usuarios.findByUsernameIgnoreCase(auth.getName()).map(u -> u.isActivo()).orElse(false)) {
            logout.logout(request, response, auth);
            response.sendRedirect(request.getContextPath() + "/login?inactiva");
            return;
        }
        chain.doFilter(request, response);
    }
}
