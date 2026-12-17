package pe.isil.sismos.web;

import java.util.List;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import pe.isil.sismos.dto.FiltroUbigeos;
import pe.isil.sismos.dto.Opcion;
import pe.isil.sismos.model.EstadoMaestro;
import pe.isil.sismos.model.RegionNatural;
import pe.isil.sismos.model.Ubigeo;
import pe.isil.sismos.service.UbigeoService;

/** Catálogo paginado de ubigeos y servicios JSON para la selección en cascada. */
@Controller
public class UbigeoController {
    private final UbigeoService ubigeos;

    public UbigeoController(UbigeoService ubigeos) {
        this.ubigeos = ubigeos;
    }

    @GetMapping("/catalogos/ubigeos")
    public String lista(@ModelAttribute("filtro") FiltroUbigeos filtro, BindingResult binding, HttpServletRequest request, Model model) {
        Page<Ubigeo> pagina = ubigeos.buscar(filtro);
        model.addAttribute("items", pagina.getContent());
        model.addAttribute("pag", Paginacion.de(pagina, request, filtro.getOrden(), filtro.getDir()));
        model.addAttribute("resumen", ubigeos.resumen());
        model.addAttribute("departamentos", ubigeos.departamentos());
        model.addAttribute("provincias", ubigeos.provincias(filtro.getDep()));
        model.addAttribute("regiones", RegionNatural.values());
        model.addAttribute("estadosMaestro", EstadoMaestro.values());
        model.addAttribute("catalogo", "ubigeos");
        model.addAttribute("titulo", "Ubigeos");
        return "catalogos/ubigeos";
    }

    @GetMapping("/api/ubigeos/provincias")
    @ResponseBody
    public List<Opcion> provincias(@RequestParam(defaultValue = "") String dep) {
        return ubigeos.provinciasActivas(dep);
    }

    @GetMapping("/api/ubigeos/distritos")
    @ResponseBody
    public List<Opcion> distritos(@RequestParam(defaultValue = "") String prov) {
        return ubigeos.distritosActivos(prov);
    }
}
