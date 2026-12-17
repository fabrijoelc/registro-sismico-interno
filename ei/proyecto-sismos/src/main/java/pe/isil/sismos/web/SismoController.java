package pe.isil.sismos.web;

import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVPrinter;
import org.springframework.data.domain.Page;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import pe.isil.sismos.dto.FiltroSismos;
import pe.isil.sismos.dto.ReporteDanoForm;
import pe.isil.sismos.dto.SeguimientoForm;
import pe.isil.sismos.dto.SismoForm;
import pe.isil.sismos.model.*;
import pe.isil.sismos.service.*;

@Controller
@RequestMapping("/sismos")
public class SismoController {
    private static final DateTimeFormatter EXPORTAR = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private final SismoService sismos;
    private final CatalogoService catalogos;
    private final ReporteDanoService danos;
    private final UbigeoService ubigeos;
    private final BitacoraService bitacora;
    private final EstacionService estaciones;

    public SismoController(SismoService s, CatalogoService c, ReporteDanoService d, UbigeoService u, BitacoraService b,
                           EstacionService estaciones) {
        sismos = s;
        catalogos = c;
        danos = d;
        ubigeos = u;
        bitacora = b;
        this.estaciones = estaciones;
    }

    @GetMapping
    public String listar(@ModelAttribute("filtro") FiltroSismos filtro, BindingResult binding, HttpServletRequest request, Model model) {
        String aviso = sismos.normalizar(filtro);
        if (binding.hasErrors()) {
            aviso = "Algún filtro tenía un formato no válido y se ignoró. Revisa las fechas ingresadas.";
        }
        Page<Sismo> pagina = sismos.buscar(filtro);
        model.addAttribute("sismos", pagina.getContent());
        model.addAttribute("pag", Paginacion.de(pagina, request, filtro.getOrden(), filtro.getDir()));
        model.addAttribute("aviso", aviso);
        prepararFiltros(model);
        return "sismos/lista";
    }

    /** Exporta a CSV el resultado completo con los filtros y el orden activos (HU27). */
    @GetMapping("/exportar")
    public void exportar(@ModelAttribute("filtro") FiltroSismos filtro, BindingResult binding, HttpServletResponse response) throws IOException {
        List<Sismo> lista = sismos.exportar(filtro);
        String nombre = "reportes-sismicos-" + LocalDateTime.now(java.time.ZoneId.of("America/Lima")).format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmm")) + ".csv";
        response.setContentType("text/csv; charset=UTF-8");
        response.setHeader("Content-Disposition", "attachment; filename=\"" + nombre + "\"");
        Writer writer = new OutputStreamWriter(response.getOutputStream(), StandardCharsets.UTF_8);
        writer.write('﻿');
        CSVFormat formato = CSVFormat.DEFAULT.builder().setDelimiter(';').setHeader("codigo", "fecha_hora", "ubigeo",
                "departamento", "provincia", "distrito", "referencia", "magnitud", "profundidad_km", "tipo_alerta",
                "estado", "canal", "latitud", "longitud", "registrado_por").build();
        try (CSVPrinter csv = new CSVPrinter(writer, formato)) {
            for (Sismo s : lista) {
                csv.printRecord(CsvSeguro.texto(s.getCodigo()), s.getFechaHora().format(EXPORTAR), CsvSeguro.texto(s.getUbigeo().getCodigo()),
                        CsvSeguro.texto(s.getUbigeo().getDepartamento()), CsvSeguro.texto(s.getUbigeo().getProvincia()), CsvSeguro.texto(s.getUbigeo().getNombre()),
                        CsvSeguro.texto(s.getReferencia()), s.getMagnitud(), s.getProfundidadKm(), CsvSeguro.texto(s.getTipoAlerta().getNombre()),
                        CsvSeguro.texto(s.getEstado().getEtiqueta()), CsvSeguro.texto(s.getCanal().getEtiqueta()), s.getLatitud(), s.getLongitud(), CsvSeguro.texto(s.getRegistradoPor()));
            }
        }
        bitacora.registrar(AccionBitacora.EXPORTACION, "SISMO", "CSV", lista.size() + " reporte(s) exportado(s) con los filtros activos");
    }

    @GetMapping("/nuevo")
    public String nuevo(Model model) {
        SismoForm form = new SismoForm();
        model.addAttribute("form", form);
        preparar(model, null, form);
        return "sismos/formulario";
    }

    @PostMapping("/nuevo")
    public String crear(@Valid @ModelAttribute("form") SismoForm form, BindingResult result, Model model, RedirectAttributes flash) {
        if (!result.hasErrors()) {
            try {
                Sismo s = sismos.guardar(null, form);
                flash.addFlashAttribute("mensaje", "El reporte sísmico " + s.getCodigo() + " se registró correctamente.");
                return "redirect:/sismos/" + s.getId();
            } catch (ReglaNegocioException e) {
                FormErrors.agregar(result, e);
            }
        }
        preparar(model, null, form);
        return "sismos/formulario";
    }

    @GetMapping("/{id}")
    public String detalle(@PathVariable Long id, Model model) {
        Sismo sismo = sismos.obtener(id);
        SeguimientoForm form = new SeguimientoForm();
        form.setEstado(sismo.getEstado());
        model.addAttribute("seguimientoForm", form);
        return prepararDetalle(model, sismo);
    }

    @PreAuthorize("hasAnyRole('ADMIN','OPERADOR')")
    @PostMapping("/{id}/seguimiento")
    public String registrarSeguimiento(@PathVariable Long id,
            @Valid @ModelAttribute("seguimientoForm") SeguimientoForm form, BindingResult result,
            Model model, RedirectAttributes flash) {
        if (!result.hasErrors()) {
            try {
                sismos.agregarSeguimiento(id, form);
                flash.addFlashAttribute("mensaje", "Seguimiento registrado.");
                return "redirect:/sismos/" + id + "#seguimiento";
            } catch (ReglaNegocioException e) {
                FormErrors.agregar(result, e);
            }
        }
        return prepararDetalle(model, sismos.obtener(id));
    }

    private String prepararDetalle(Model model, Sismo sismo) {
        Long id = sismo.getId();
        model.addAttribute("sismo", sismo);
        model.addAttribute("danos", danos.listar(id));
        model.addAttribute("seguimientos", sismos.historial(id));
        model.addAttribute("estados", EstadoSismo.values());
        return "sismos/detalle";
    }

    @GetMapping("/{id}/editar")
    public String editar(@PathVariable Long id, Model model) {
        SismoForm form = sismos.formulario(sismos.obtener(id));
        model.addAttribute("form", form);
        preparar(model, id, form);
        return "sismos/formulario";
    }

    @PostMapping("/{id}/editar")
    public String actualizar(@PathVariable Long id, @Valid @ModelAttribute("form") SismoForm form, BindingResult result,
                             Model model, RedirectAttributes flash) {
        sismos.obtener(id);
        if (!result.hasErrors()) {
            try {
                sismos.guardar(id, form);
                flash.addFlashAttribute("mensaje", "Los cambios del reporte se guardaron correctamente.");
                return "redirect:/sismos/" + id;
            } catch (ReglaNegocioException e) {
                FormErrors.agregar(result, e);
            }
        }
        preparar(model, id, form);
        return "sismos/formulario";
    }

    @GetMapping("/{id}/baja")
    public String confirmarBaja(@PathVariable Long id, Model model) {
        model.addAttribute("sismo", sismos.obtener(id));
        model.addAttribute("tieneDanos", !danos.listar(id).isEmpty());
        return "sismos/baja";
    }

    @PostMapping("/{id}/baja")
    public String baja(@PathVariable Long id, RedirectAttributes flash) {
        try {
            Sismo s = sismos.obtener(id);
            sismos.darBaja(id);
            flash.addFlashAttribute("mensaje", "El reporte " + s.getCodigo() + " fue dado de baja. Puedes restaurarlo desde el archivo de bajas.");
            return "redirect:/sismos";
        } catch (ReglaNegocioException e) {
            flash.addFlashAttribute("error", e.getMessage());
            return "redirect:/sismos/" + id;
        }
    }

    @GetMapping("/archivo")
    public String archivo(@ModelAttribute("filtro") FiltroSismos filtro, BindingResult binding, HttpServletRequest request, Model model) {
        Page<Sismo> pagina = sismos.archivo(filtro);
        model.addAttribute("sismos", pagina.getContent());
        model.addAttribute("pag", Paginacion.de(pagina, request, filtro.getOrden(), filtro.getDir()));
        return "sismos/archivo";
    }

    @GetMapping("/{id}/restaurar")
    public String confirmarRestauracion(@PathVariable Long id, Model model) {
        model.addAttribute("sismo", sismos.obtenerArchivado(id));
        return "sismos/restaurar";
    }

    @PostMapping("/{id}/restaurar")
    public String restaurar(@PathVariable Long id, RedirectAttributes flash) {
        Sismo s = sismos.restaurar(id);
        flash.addFlashAttribute("mensaje", "El reporte " + s.getCodigo() + " volvió al listado activo con su estado " + s.getEstado() + ".");
        return "redirect:/sismos/" + id;
    }

    @GetMapping("/{id}/danos/nuevo")
    public String nuevoDano(@PathVariable Long id, Model model) {
        model.addAttribute("form", new ReporteDanoForm());
        prepararDano(model, id);
        return "sismos/dano-formulario";
    }

    @PostMapping("/{id}/danos/nuevo")
    public String crearDano(@PathVariable Long id, @Valid @ModelAttribute("form") ReporteDanoForm form, BindingResult result,
                            Model model, RedirectAttributes flash) {
        sismos.obtener(id);
        if (!result.hasErrors()) {
            try {
                danos.registrar(id, form);
                flash.addFlashAttribute("mensaje", "El reporte de daño quedó asociado al sismo.");
                return "redirect:/sismos/" + id + "#danos";
            } catch (ReglaNegocioException e) {
                FormErrors.agregar(result, e);
            }
        }
        prepararDano(model, id);
        return "sismos/dano-formulario";
    }

    private void prepararFiltros(Model model) {
        model.addAttribute("estados", EstadoSismo.values());
        model.addAttribute("departamentos", ubigeos.departamentos());
        model.addAttribute("alertas", catalogos.todasLasAlertas());
    }

    /** Opciones del formulario: alertas activas y las listas en cascada del ubigeo seleccionado. */
    private void preparar(Model model, Long id, SismoForm form) {
        String dep = form.getDepartamento() == null ? "" : form.getDepartamento();
        String prov = form.getProvincia() == null ? "" : form.getProvincia();
        model.addAttribute("id", id);
        model.addAttribute("editando", id != null);
        model.addAttribute("departamentos", ubigeos.departamentosActivos());
        model.addAttribute("provincias", ubigeos.provinciasActivas(dep));
        model.addAttribute("distritos", prov.startsWith(dep) ? ubigeos.distritosActivos(prov) : List.of());
        model.addAttribute("tiposAlerta", catalogos.alertasActivas());
        Estacion actual = id == null ? null : sismos.obtener(id).getEstacion();
        model.addAttribute("estaciones", estaciones.opciones(actual));
        model.addAttribute("canales", CanalRecepcion.values());
        model.addAttribute("estados", EstadoSismo.values());
    }

    private void prepararDano(Model model, Long id) {
        model.addAttribute("sismo", sismos.obtener(id));
        model.addAttribute("tiposDano", catalogos.danosActivos());
    }
}
