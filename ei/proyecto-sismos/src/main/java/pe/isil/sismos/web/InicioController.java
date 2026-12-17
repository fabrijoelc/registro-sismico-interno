package pe.isil.sismos.web;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;

@Controller
public class InicioController {

    @GetMapping("/")
    public String inicio() {
        return "redirect:/panel";
    }

    @GetMapping("/login")
    public String login(Authentication auth) {
        if (auth != null && auth.isAuthenticated() && !(auth instanceof AnonymousAuthenticationToken)) {
            return "redirect:/panel";
        }
        return "login";
    }

    /** Destino del AccessDeniedHandler (también recibe el POST denegado reenviado). */
    @RequestMapping("/acceso-denegado")
    @ResponseStatus(HttpStatus.FORBIDDEN)
    public String accesoDenegado(HttpServletRequest request, Model model) {
        model.addAttribute("motivo", request.getAttribute("motivoDenegado") == null ? "rol" : request.getAttribute("motivoDenegado"));
        model.addAttribute("ruta", request.getAttribute("rutaDenegada"));
        return "error/acceso-denegado";
    }
}
