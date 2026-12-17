package pe.isil.sismos.web;

import jakarta.servlet.http.HttpServletRequest;
import java.util.Set;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import pe.isil.sismos.model.Sismo;
import pe.isil.sismos.service.SeguimientoService;
import pe.isil.sismos.service.Validacion;

/** Bandeja de seguimiento: consulta para los tres perfiles; las actualizaciones se registran en el detalle del sismo. */
@Controller
public class SeguimientoController {
    private static final Set<String> VISTAS = Set.of("abiertos", "PENDIENTE", "EN_VERIFICACION");
    private final SeguimientoService seguimiento;

    public SeguimientoController(SeguimientoService seguimiento) {
        this.seguimiento = seguimiento;
    }

    @GetMapping("/seguimiento")
    public String bandeja(@RequestParam(defaultValue = "abiertos") String vista, @RequestParam(defaultValue = "0") int page,
                          @RequestParam(defaultValue = "25") int size, HttpServletRequest request, Model model) {
        String seleccion = VISTAS.contains(vista) ? vista : "abiertos";
        Page<Sismo> cola = seguimiento.cola(seleccion, Math.max(page, 0), Validacion.tamanoPagina(size));
        model.addAttribute("vista", seleccion);
        model.addAttribute("resumen", seguimiento.resumen());
        model.addAttribute("cola", cola.getContent());
        model.addAttribute("pag", Paginacion.de(cola, request, "fecha", "asc"));
        model.addAttribute("actividad", seguimiento.actividadReciente());
        model.addAttribute("servicio", seguimiento);
        return "seguimiento/index";
    }
}
