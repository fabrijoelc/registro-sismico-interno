package pe.isil.sismos.web;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import pe.isil.sismos.dto.FiltroPanel;
import pe.isil.sismos.dto.Grafico;
import pe.isil.sismos.dto.Panel;
import pe.isil.sismos.service.CatalogoService;
import pe.isil.sismos.service.DashboardService;
import pe.isil.sismos.service.UbigeoService;

@Controller
public class PanelController {
    private final DashboardService dashboard;
    private final UbigeoService ubigeos;
    private final CatalogoService catalogos;
    private final ObjectMapper json;

    public PanelController(DashboardService dashboard, UbigeoService ubigeos, CatalogoService catalogos, ObjectMapper json) {
        this.dashboard = dashboard;
        this.ubigeos = ubigeos;
        this.catalogos = catalogos;
        this.json = json;
    }

    @GetMapping("/panel")
    public String panel(@ModelAttribute("filtro") FiltroPanel filtro, BindingResult binding, Model model) throws JsonProcessingException {
        Panel panel = dashboard.calcular(filtro);
        if (binding.hasErrors() && panel.getAviso() == null) {
            panel.setAviso("Algún filtro tenía un formato no válido y se ignoró.");
        }
        model.addAttribute("panel", panel);
        List<Grafico> graficos = PanelGraficos.de(panel);
        Map<String, String> datos = new LinkedHashMap<>();
        for (Grafico g : graficos) {
            datos.put(g.clave(), json.writeValueAsString(g));
        }
        model.addAttribute("graficos", graficos);
        model.addAttribute("datosGraficos", datos);
        model.addAttribute("departamentos", ubigeos.departamentos());
        model.addAttribute("alertas", catalogos.todasLasAlertas());
        return "panel/index";
    }
}
