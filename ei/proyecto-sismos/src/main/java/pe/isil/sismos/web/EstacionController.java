package pe.isil.sismos.web;

import java.util.List;
import java.util.Set;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import pe.isil.sismos.dto.EstacionForm;
import pe.isil.sismos.model.Estacion;
import pe.isil.sismos.model.EstadoMaestro;
import pe.isil.sismos.service.EstacionService;
import pe.isil.sismos.service.ReglaNegocioException;
import pe.isil.sismos.service.UbigeoService;
import pe.isil.sismos.service.Validacion;

@Controller
@RequestMapping("/estaciones")
public class EstacionController {
    private final EstacionService estaciones;
    private final UbigeoService ubigeos;

    public EstacionController(EstacionService estaciones, UbigeoService ubigeos) {
        this.estaciones = estaciones;
        this.ubigeos = ubigeos;
    }

    @GetMapping
    public String lista(@RequestParam(defaultValue = "") String q, @RequestParam(defaultValue = "0") int page,
                        @RequestParam(defaultValue = "25") int size, @RequestParam(defaultValue = "codigo") String orden,
                        @RequestParam(defaultValue = "asc") String dir, HttpServletRequest request, Model model) {
        String texto = Validacion.limpiar(q);
        if (texto.length() > 100) {
            texto = texto.substring(0, 100);
        }
        String campo = Set.of("codigo", "nombre", "estado").contains(orden) ? orden : "codigo";
        String direccion = "desc".equals(dir) ? "desc" : "asc";
        Page<Estacion> pagina = estaciones.buscar(texto, Math.max(page, 0), Validacion.tamanoPagina(size), campo, direccion);
        model.addAttribute("estaciones", pagina.getContent());
        model.addAttribute("q", texto);
        model.addAttribute("pag", Paginacion.de(pagina, request, campo, direccion));
        return "estaciones/lista";
    }

    @GetMapping("/{id}")
    public String detalle(@PathVariable Long id, Model model) {
        model.addAttribute("estacion", estaciones.obtener(id));
        model.addAttribute("eventos", estaciones.eventosRecientes(id));
        return "estaciones/detalle";
    }

    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping("/nuevo")
    public String nueva(Model model) {
        EstacionForm form = new EstacionForm();
        model.addAttribute("form", form);
        return preparar(model, null, form);
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping("/nuevo")
    public String crear(@Valid @ModelAttribute("form") EstacionForm form, BindingResult result, Model model,
                        RedirectAttributes flash) {
        return guardar(null, form, result, model, flash);
    }

    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping("/{id}/editar")
    public String editar(@PathVariable Long id, Model model) {
        EstacionForm form = estaciones.formulario(estaciones.obtener(id));
        model.addAttribute("form", form);
        return preparar(model, id, form);
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping("/{id}/editar")
    public String actualizar(@PathVariable Long id, @Valid @ModelAttribute("form") EstacionForm form,
                             BindingResult result, Model model, RedirectAttributes flash) {
        return guardar(id, form, result, model, flash);
    }

    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping("/{id}/estado")
    public String confirmarEstado(@PathVariable Long id, Model model) {
        Estacion estacion = estaciones.obtener(id);
        model.addAttribute("estacion", estacion);
        model.addAttribute("destino", estacion.isActivo() ? EstadoMaestro.INACTIVO : EstadoMaestro.ACTIVO);
        return "estaciones/estado";
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping("/{id}/estado")
    public String cambiarEstado(@PathVariable Long id, @RequestParam EstadoMaestro estado, RedirectAttributes flash) {
        try {
            estaciones.cambiarEstado(id, estado);
            flash.addFlashAttribute("mensaje", "El estado de la estación se actualizó.");
        } catch (ReglaNegocioException e) {
            flash.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/estaciones/" + id;
    }

    private String guardar(Long id, EstacionForm form, BindingResult result, Model model, RedirectAttributes flash) {
        if (!result.hasErrors()) {
            try {
                Estacion guardada = estaciones.guardar(id, form);
                flash.addFlashAttribute("mensaje", "La estación se guardó correctamente.");
                return "redirect:/estaciones/" + guardada.getId();
            } catch (ReglaNegocioException e) {
                FormErrors.agregar(result, e);
            }
        }
        return preparar(model, id, form);
    }

    private String preparar(Model model, Long id, EstacionForm form) {
        String departamento = Validacion.limpiar(form.getDepartamento());
        String provincia = Validacion.limpiar(form.getProvincia());
        model.addAttribute("id", id);
        model.addAttribute("departamentos", ubigeos.departamentosActivos());
        model.addAttribute("provincias", ubigeos.provinciasActivas(departamento));
        model.addAttribute("distritos", provincia.startsWith(departamento) ? ubigeos.distritosActivos(provincia) : List.of());
        return "estaciones/formulario";
    }
}
