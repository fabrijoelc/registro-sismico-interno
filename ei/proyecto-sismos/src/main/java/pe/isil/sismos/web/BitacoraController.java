package pe.isil.sismos.web;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import pe.isil.sismos.dto.FiltroBitacora;
import pe.isil.sismos.model.AccionBitacora;
import pe.isil.sismos.model.Bitacora;
import pe.isil.sismos.service.BitacoraService;

@Controller
public class BitacoraController {
    private final BitacoraService bitacora;

    public BitacoraController(BitacoraService bitacora) {
        this.bitacora = bitacora;
    }

    @GetMapping("/bitacora")
    public String lista(@ModelAttribute("filtro") FiltroBitacora filtro, BindingResult binding, HttpServletRequest request, Model model) {
        Page<Bitacora> pagina = bitacora.buscar(filtro);
        model.addAttribute("registros", pagina.getContent());
        model.addAttribute("pag", Paginacion.de(pagina, request, "fecha", filtro.getDir()));
        model.addAttribute("usuarios", bitacora.usuarios());
        model.addAttribute("acciones", AccionBitacora.values());
        return "bitacora/lista";
    }
}
