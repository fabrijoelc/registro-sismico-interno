package pe.isil.sismos.web;

import java.io.IOException;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import pe.isil.sismos.model.TipoImportacion;
import pe.isil.sismos.repository.ImportacionRepository;
import pe.isil.sismos.service.ImportacionEnSegundoPlano;
import pe.isil.sismos.service.ImportacionException;
import pe.isil.sismos.service.ImportacionService;
import pe.isil.sismos.service.ReglaNegocioException;
import pe.isil.sismos.service.UbigeoService;

@Controller
@RequestMapping("/importaciones")
public class ImportacionController {
    private final ImportacionService importaciones;
    private final ImportacionRepository historial;
    private final UbigeoService ubigeos;
    private final ImportacionEnSegundoPlano segundoPlano;

    public ImportacionController(ImportacionService i, ImportacionRepository h, UbigeoService u,
                                 ImportacionEnSegundoPlano segundoPlano) {
        importaciones = i;
        historial = h;
        ubigeos = u;
        this.segundoPlano = segundoPlano;
    }

    @GetMapping
    public String inicio(@RequestParam(defaultValue = "UBIGEO") String tipo, Model model) {
        model.addAttribute("tipoSeleccionado", tipo);
        preparar(model);
        return "importaciones/index";
    }

    @PostMapping
    public String importar(@RequestParam(defaultValue = "") String tipo, @RequestParam(required = false) MultipartFile archivo,
                           Model model) throws IOException {
        model.addAttribute("tipoSeleccionado", tipo);
        try {
            byte[] bytes = archivo == null ? new byte[0] : archivo.getBytes();
            String nombre = archivo == null ? "" : archivo.getOriginalFilename();
            model.addAttribute("resultado", importaciones.importar(tipo, nombre, bytes));
        } catch (ImportacionException e) {
            model.addAttribute("errorImportacion", e.getMessage());
            model.addAttribute("errores", e.getErrores());
        } catch (DataIntegrityViolationException e) {
            model.addAttribute("errorImportacion", "La base rechazó la carga por un dato duplicado o una referencia inválida. No se guardó ninguna fila.");
        }
        preparar(model);
        return "importaciones/index";
    }

    @PostMapping("/trabajos")
    public String encolar(@RequestParam(defaultValue = "") String tipo, @RequestParam(required = false) MultipartFile archivo,
                          Model model) throws IOException {
        try {
            byte[] bytes = archivo == null ? new byte[0] : archivo.getBytes();
            String nombre = archivo == null ? "" : archivo.getOriginalFilename();
            UUID id = segundoPlano.iniciar(tipo, nombre, bytes);
            return "redirect:/importaciones/trabajos/" + id;
        } catch (ImportacionException e) {
            model.addAttribute("errorImportacion", e.getMessage());
            model.addAttribute("errores", e.getErrores());
        } catch (ReglaNegocioException e) {
            model.addAttribute("errorImportacion", e.getMessage());
        }
        model.addAttribute("tipoSeleccionado", tipo);
        preparar(model);
        return "importaciones/index";
    }

    @GetMapping("/trabajos/{id}")
    public String trabajo(@PathVariable UUID id, Model model) {
        model.addAttribute("trabajo", segundoPlano.consultar(id));
        return "importaciones/trabajo";
    }

    public record Progreso(String estado, String etiqueta, boolean enCurso, int procesadas, int total,
                           int porcentaje, long segundos, String hilo) { }

    @GetMapping("/trabajos/{id}/estado")
    @ResponseBody
    public ResponseEntity<Progreso> estado(@PathVariable UUID id) {
        var trabajo = segundoPlano.consultar(id);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(new Progreso(trabajo.estado().name(), trabajo.estado().getEtiqueta(), trabajo.enCurso(),
                        trabajo.getProcesadas(), trabajo.getTotalFilas(), trabajo.getPorcentaje(), trabajo.getSegundos(),
                        trabajo.hilo()));
    }

    private void preparar(Model model) {
        model.addAttribute("tipos", TipoImportacion.values());
        model.addAttribute("historial", historial.findTop12ByOrderByFechaDescIdDesc());
        model.addAttribute("resumenUbigeos", ubigeos.resumen());
        model.addAttribute("trabajos", segundoPlano.recientes());
    }
}
