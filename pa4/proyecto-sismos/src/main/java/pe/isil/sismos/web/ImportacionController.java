package pe.isil.sismos.web;

import java.io.IOException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import pe.isil.sismos.model.TipoImportacion;
import pe.isil.sismos.repository.ImportacionRepository;
import pe.isil.sismos.service.ImportacionException;
import pe.isil.sismos.service.ImportacionService;
import pe.isil.sismos.service.UbigeoService;

@Controller
@RequestMapping("/importaciones")
public class ImportacionController {
    private final ImportacionService importaciones;
    private final ImportacionRepository historial;
    private final UbigeoService ubigeos;

    public ImportacionController(ImportacionService i, ImportacionRepository h, UbigeoService u) {
        importaciones = i;
        historial = h;
        ubigeos = u;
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

    private void preparar(Model model) {
        model.addAttribute("tipos", TipoImportacion.values());
        model.addAttribute("historial", historial.findTop12ByOrderByFechaDescIdDesc());
        model.addAttribute("resumenUbigeos", ubigeos.resumen());
    }
}
