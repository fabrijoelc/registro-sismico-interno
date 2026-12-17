package pe.isil.sismos.web;

import jakarta.persistence.criteria.Predicate;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Set;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import pe.isil.sismos.model.EstadoMaestro;
import pe.isil.sismos.model.Estacion;
import pe.isil.sismos.model.Sismo;
import pe.isil.sismos.repository.EstacionRepository;
import pe.isil.sismos.repository.SismoRepository;
import pe.isil.sismos.service.UbigeoService;
import pe.isil.sismos.service.UsgsService;

@Controller
public class MapaController {
    private static final int LIMITE = 200;
    private static final Set<String> PERIODOS = Set.of("30", "90", "365", "todo");
    private static final ZoneId LIMA = ZoneId.of("America/Lima");
    private final SismoRepository sismos;
    private final UbigeoService ubigeos;
    private final UsgsService usgs;
    private final EstacionRepository estaciones;
    private final ObjectMapper json;

    public MapaController(SismoRepository sismos, UbigeoService ubigeos, UsgsService usgs,
                          EstacionRepository estaciones, ObjectMapper json) {
        this.sismos = sismos;
        this.ubigeos = ubigeos;
        this.usgs = usgs;
        this.estaciones = estaciones;
        this.json = json;
    }

    @GetMapping("/mapa")
    public String mostrar(@RequestParam(defaultValue = "todo") String periodo,
                          @RequestParam(defaultValue = "") String dep,
                          Model modelo) throws JsonProcessingException {
        String rango = PERIODOS.contains(periodo) ? periodo : "todo";
        String departamento = dep.matches("(?:0[1-9]|1[0-9]|2[0-5])") ? dep : "";
        LocalDate desde = rango.equals("todo") ? null
                : LocalDate.now(LIMA).minusDays(Integer.parseInt(rango) - 1L);
        var pagina = sismos.findAll((raiz, consulta, cb) -> {
            var condiciones = new ArrayList<Predicate>();
            condiciones.add(cb.isTrue(raiz.get("activo")));
            condiciones.add(cb.isNotNull(raiz.get("latitud")));
            condiciones.add(cb.isNotNull(raiz.get("longitud")));
            if (desde != null) {
                condiciones.add(cb.greaterThanOrEqualTo(raiz.get("fechaHora"), desde.atStartOfDay()));
            }
            if (!departamento.isEmpty()) {
                condiciones.add(cb.like(raiz.get("ubigeo").get("codigo"), departamento + "%"));
            }
            return cb.and(condiciones.toArray(Predicate[]::new));
        }, PageRequest.of(0, LIMITE, Sort.by(Sort.Direction.DESC, "fechaHora", "id")));
        modelo.addAttribute("puntos", pagina.getContent().stream().map(PuntoMapa::desde).toList());
        modelo.addAttribute("total", pagina.getTotalElements());
        modelo.addAttribute("periodo", rango);
        modelo.addAttribute("dep", departamento);
        modelo.addAttribute("departamentos", ubigeos.departamentos());
        var activas = estaciones.findByEstadoOrderByNombreAscCodigoAsc(EstadoMaestro.ACTIVO).stream()
                .filter(e -> departamento.isEmpty() || e.getUbigeo().getCodigo().startsWith(departamento))
                .map(PuntoEstacion::desde).toList();
        modelo.addAttribute("totalEstaciones", activas.size());
        modelo.addAttribute("estacionesJson", json.writeValueAsString(activas));
        return "mapa/index";
    }

    @ResponseBody
    @GetMapping("/api/mapa/usgs")
    public UsgsService.Consulta consultarUsgs() {
        return usgs.consultar();
    }

    public record PuntoEstacion(Long id, String codigo, String nombre, String lugar, double latitud, double longitud) {
        static PuntoEstacion desde(Estacion e) {
            return new PuntoEstacion(e.getId(), e.getCodigo(), e.getNombre(), e.getUbigeo().getNombre() + ", "
                    + e.getUbigeo().getDepartamento(), e.getLatitud().doubleValue(), e.getLongitud().doubleValue());
        }
    }

    public record PuntoMapa(Long id, String codigo, String lugar, double magnitud, double latitud, double longitud) {
        static PuntoMapa desde(Sismo sismo) {
            return new PuntoMapa(sismo.getId(), sismo.getCodigo(), sismo.getUbigeo().getNombre(),
                    sismo.getMagnitud().doubleValue(), sismo.getLatitud().doubleValue(), sismo.getLongitud().doubleValue());
        }
    }
}
