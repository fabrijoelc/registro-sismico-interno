package pe.isil.sismos.web;

import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import pe.isil.sismos.dto.UsuarioForm;
import pe.isil.sismos.model.Usuario;
import pe.isil.sismos.service.ReglaNegocioException;
import pe.isil.sismos.service.UsuarioService;

@Controller
@RequestMapping("/usuarios")
public class UsuarioController {
    private final UsuarioService usuarios;

    public UsuarioController(UsuarioService usuarios) {
        this.usuarios = usuarios;
    }

    @GetMapping
    public String lista(Model model) {
        model.addAttribute("usuarios", usuarios.listar());
        return "usuarios/lista";
    }

    @GetMapping("/nuevo")
    public String nuevo(Model model) {
        model.addAttribute("form", new UsuarioForm());
        return "usuarios/formulario";
    }

    @PostMapping("/nuevo")
    public String crear(@Valid @ModelAttribute("form") UsuarioForm form, BindingResult result, RedirectAttributes flash) {
        if (!result.hasErrors()) {
            try {
                Usuario u = usuarios.crear(form);
                flash.addFlashAttribute("mensaje", "La cuenta «" + u.getUsername() + "» se creó con rol " + u.getRol().getEtiqueta() + ". Su contraseña se guardó cifrada.");
                return "redirect:/usuarios";
            } catch (ReglaNegocioException e) {
                FormErrors.agregar(result, e);
            }
        }
        form.setPassword("");
        form.setConfirmacion("");
        return "usuarios/formulario";
    }

    @GetMapping("/{id}/estado")
    public String confirmarEstado(@PathVariable Long id, Model model) {
        model.addAttribute("usuario", usuarios.obtener(id));
        return "usuarios/estado";
    }

    @PostMapping("/{id}/estado")
    public String cambiarEstado(@PathVariable Long id, RedirectAttributes flash) {
        try {
            Usuario u = usuarios.cambiarEstado(id);
            flash.addFlashAttribute("mensaje", u.isActivo()
                    ? "La cuenta «" + u.getUsername() + "» fue activada."
                    : "La cuenta «" + u.getUsername() + "» fue desactivada y ya no podrá iniciar sesión.");
        } catch (ReglaNegocioException e) {
            flash.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/usuarios";
    }
}
