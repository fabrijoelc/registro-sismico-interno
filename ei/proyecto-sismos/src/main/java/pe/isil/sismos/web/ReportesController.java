package pe.isil.sismos.web;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVPrinter;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import pe.isil.sismos.dto.FiltroPanel;
import pe.isil.sismos.dto.Grafico;
import pe.isil.sismos.dto.ReporteGrafico;
import pe.isil.sismos.model.AccionBitacora;
import pe.isil.sismos.service.BitacoraService;
import pe.isil.sismos.service.CatalogoService;
import pe.isil.sismos.service.ReportesService;
import java.time.ZoneId;
import pe.isil.sismos.service.UbigeoService;

/** Reportes gráficos (HU57-HU58): disponibles para los tres perfiles porque solo consultan. */
@Controller
public class ReportesController {
    private static final ZoneId LIMA = ZoneId.of("America/Lima");
    private final ReportesService reportes;
    private final UbigeoService ubigeos;
    private final CatalogoService catalogos;
    private final BitacoraService bitacora;
    private final ObjectMapper json;

    public ReportesController(ReportesService reportes, UbigeoService ubigeos, CatalogoService catalogos,
                              BitacoraService bitacora, ObjectMapper json) {
        this.reportes = reportes;
        this.ubigeos = ubigeos;
        this.catalogos = catalogos;
        this.bitacora = bitacora;
        this.json = json;
    }

    @GetMapping("/reportes")
    public String ver(@ModelAttribute("filtro") FiltroPanel filtro, BindingResult binding, Model model) throws JsonProcessingException {
        ReporteGrafico reporte = reportes.calcular(filtro);
        if (binding.hasErrors() && reporte.getFiltros().getAviso() == null) {
            reporte.getFiltros().setAviso("Algún filtro tenía un formato no válido y se ignoró.");
        }
        Map<String, String> datos = new LinkedHashMap<>();
        for (Grafico g : reporte.getGraficos()) {
            datos.put(g.clave(), json.writeValueAsString(g));
        }
        model.addAttribute("reporte", reporte);
        model.addAttribute("panel", reporte.getFiltros());
        model.addAttribute("datosGraficos", datos);
        model.addAttribute("generado", LocalDateTime.now(LIMA));
        model.addAttribute("departamentos", ubigeos.departamentos());
        model.addAttribute("alertas", catalogos.todasLasAlertas());
        return "reportes/index";
    }

    /** Exporta los valores de todos los gráficos con los filtros activos; separador punto y coma para Excel. */
    @GetMapping("/reportes/datos.csv")
    public void exportar(@ModelAttribute("filtro") FiltroPanel filtro, BindingResult binding, HttpServletResponse response) throws IOException {
        ReporteGrafico reporte = reportes.calcular(filtro);
        String nombre = "reportes-graficos-" + LocalDateTime.now(LIMA).format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmm")) + ".csv";
        response.setContentType("text/csv; charset=UTF-8");
        response.setHeader("Content-Disposition", "attachment; filename=\"" + nombre + "\"");
        Writer writer = new OutputStreamWriter(response.getOutputStream(), StandardCharsets.UTF_8);
        writer.write('﻿');
        CSVFormat formato = CSVFormat.DEFAULT.builder().setDelimiter(';')
                .setHeader("grafico", "categoria", "serie", "valor", "desde", "hasta", "departamento", "alerta").build();
        var f = reporte.getFiltros();
        int filas = 0;
        try (CSVPrinter csv = new CSVPrinter(writer, formato)) {
            for (Grafico g : reporte.getGraficos()) {
                for (Grafico.Serie s : g.series()) {
                    if (g.tipo().equals("scatter")) {
                        for (Grafico.Punto p : s.puntos()) {
                            csv.printRecord(CsvSeguro.texto(g.titulo()), CsvSeguro.texto(p.etiqueta()), "magnitud|profundidad_km",
                                    Grafico.numero(p.x()) + "|" + Grafico.numero(p.y()), f.getDesde(), f.getHasta(),
                                    CsvSeguro.texto(f.getDepNombre()), CsvSeguro.texto(f.getAlertaNombre()));
                            filas++;
                        }
                        continue;
                    }
                    for (int i = 0; i < g.etiquetas().size(); i++) {
                        csv.printRecord(CsvSeguro.texto(g.titulo()), CsvSeguro.texto(g.etiquetas().get(i)), CsvSeguro.texto(s.nombre()),
                                Grafico.numero(s.valores().get(i)), f.getDesde(), f.getHasta(),
                                CsvSeguro.texto(f.getDepNombre()), CsvSeguro.texto(f.getAlertaNombre()));
                        filas++;
                    }
                }
            }
        }
        bitacora.registrar(AccionBitacora.EXPORTACION, "REPORTE", "GRAFICOS",
                filas + " valor(es) de " + reporte.getGraficos().size() + " gráficos exportados con los filtros activos");
    }
}
