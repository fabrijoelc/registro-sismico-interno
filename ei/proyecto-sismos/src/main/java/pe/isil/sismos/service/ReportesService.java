package pe.isil.sismos.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.util.UriComponentsBuilder;
import pe.isil.sismos.dto.FilaDano;
import pe.isil.sismos.dto.FilaReporte;
import pe.isil.sismos.dto.FiltroPanel;
import pe.isil.sismos.dto.Grafico;
import pe.isil.sismos.dto.Grafico.Punto;
import pe.isil.sismos.dto.Grafico.Serie;
import pe.isil.sismos.dto.Panel;
import pe.isil.sismos.dto.ReporteGrafico;
import pe.isil.sismos.model.CanalRecepcion;
import pe.isil.sismos.model.ColorAlerta;
import pe.isil.sismos.model.EstadoSismo;
import pe.isil.sismos.model.SectorDano;
import pe.isil.sismos.repository.ReporteDanoRepository;
import pe.isil.sismos.repository.SismoRepository;

/**
 * Reportes gráficos del registro sísmico. Todos los gráficos se calculan sobre el mismo conjunto de
 * sismos activos que el panel (periodo por fecha del evento, departamento y tipo de alerta), excepto la
 * actividad de registro, que usa la fecha de creación del reporte (HU31).
 */
@Service
@Transactional(readOnly = true)
public class ReportesService {
    /** Paleta categórica validada (orden fijo, nunca cíclico). Los tonos claros siempre llevan tabla y leyenda con valores. */
    static final List<String> CATEGORICA = List.of("#257de0", "#f47230", "#00b894", "#f2a600");
    static final String SERIE = "#257de0";
    static final String OTROS = "#9aa7b1";
    private static final Map<ColorAlerta, String> COLOR_ALERTA = Map.of(
            ColorAlerta.VERDE, "#0aac23", ColorAlerta.AMARILLO, "#fbb315",
            ColorAlerta.NARANJA, "#f18a59", ColorAlerta.ROJO, "#dc3c3d");
    private static final String[] MESES = {"ene", "feb", "mar", "abr", "may", "jun", "jul", "ago", "sep", "oct", "nov", "dic"};
    private static final DateTimeFormatter DIA = DateTimeFormatter.ofPattern("dd/MM");
    private static final int DIAS_MAXIMOS_SERIE_DIARIA = 62;
    private static final int MAX_DIAS_ACTIVIDAD = 400;
    private static final int MAX_PUNTOS = 600;
    private static final int CATEGORIAS_VISIBLES = 10;

    private final DashboardService dashboard;
    private final SismoRepository sismos;
    private final ReporteDanoRepository danos;

    public ReportesService(DashboardService dashboard, SismoRepository sismos, ReporteDanoRepository danos) {
        this.dashboard = dashboard;
        this.sismos = sismos;
        this.danos = danos;
    }

    public ReporteGrafico calcular(FiltroPanel filtro) {
        Panel f = dashboard.resolverFiltros(filtro);
        LocalDateTime inicio = f.getDesde().atStartOfDay();
        LocalDateTime fin = f.getHasta().plusDays(1).atStartOfDay();
        List<FilaReporte> filas = sismos.filasReporte(inicio, fin, f.getDep(), f.getAlerta());
        List<FilaDano> reportesDano = danos.filasPanel(inicio, fin, f.getDep(), f.getAlerta());
        LocalDate inicioActividad = inicioActividad(f);
        List<LocalDateTime> registros = sismos.fechasRegistro(inicioActividad.atStartOfDay(), fin, f.getDep(), f.getAlerta());

        ReporteGrafico r = new ReporteGrafico();
        r.setFiltros(f);
        r.setTotal(filas.size());
        r.setResumen(resumen(filas, reportesDano));
        String base = enlaceSismos(f);
        r.setGraficos(List.of(
                evolucion(f, filas),
                estados(filas, base),
                departamentos(filas, base),
                magnitudes(filas),
                profundidades(filas),
                alertas(filas),
                sectores(reportesDano),
                estaciones(filas),
                canales(filas),
                dispersion(filas),
                actividad(f, registros)));
        return r;
    }

    // ------------------------------------------------------------------ resumen

    private List<ReporteGrafico.Resumen> resumen(List<FilaReporte> filas, List<FilaDano> reportesDano) {
        long total = filas.size();
        String magnitud = promedio(filas, FilaReporte::magnitud);
        String profundidad = promedio(filas, FilaReporte::profundidadKm);
        long verificados = filas.stream().filter(x -> x.estado() == EstadoSismo.VERIFICADO).count();
        long conDanos = reportesDano.stream().map(FilaDano::sismoId).distinct().count();
        return List.of(
                new ReporteGrafico.Resumen("Sismos en el periodo", String.valueOf(total),
                        filas.stream().map(FilaReporte::departamento).distinct().count() + " departamento(s)"),
                new ReporteGrafico.Resumen("Magnitud promedio", magnitud,
                        filas.stream().map(FilaReporte::magnitud).max(Comparator.naturalOrder())
                                .map(m -> "Máxima " + m.stripTrailingZeros().toPlainString()).orElse("Sin eventos")),
                new ReporteGrafico.Resumen("Profundidad promedio", profundidad.equals("—") ? profundidad : profundidad + " km",
                        filas.stream().filter(x -> x.profundidadKm().compareTo(BigDecimal.valueOf(70)) < 0).count() + " superficial(es)"),
                new ReporteGrafico.Resumen("Verificados", porcentaje(verificados, total) + " %", verificados + " de " + total + " sismos"),
                new ReporteGrafico.Resumen("Sismos con daños", String.valueOf(conDanos), reportesDano.size() + " reporte(s) de daño"));
    }

    // ------------------------------------------------------------------ gráficos

    private Grafico evolucion(Panel f, List<FilaReporte> filas) {
        long dias = ChronoUnit.DAYS.between(f.getDesde(), f.getHasta()) + 1;
        List<String> etiquetas = new ArrayList<>();
        List<Double> todos = new ArrayList<>();
        List<Double> verificados = new ArrayList<>();
        String unidad;
        if (dias <= DIAS_MAXIMOS_SERIE_DIARIA) {
            unidad = "día";
            Map<LocalDate, List<FilaReporte>> porDia = filas.stream().collect(Collectors.groupingBy(x -> x.fechaHora().toLocalDate()));
            for (LocalDate d = f.getDesde(); !d.isAfter(f.getHasta()); d = d.plusDays(1)) {
                List<FilaReporte> grupo = porDia.getOrDefault(d, List.of());
                etiquetas.add(d.format(DIA));
                todos.add((double) grupo.size());
                verificados.add((double) grupo.stream().filter(x -> x.estado() == EstadoSismo.VERIFICADO).count());
            }
        } else {
            unidad = "mes";
            Map<YearMonth, List<FilaReporte>> porMes = filas.stream().collect(Collectors.groupingBy(x -> YearMonth.from(x.fechaHora())));
            for (YearMonth m = YearMonth.from(f.getDesde()); !m.isAfter(YearMonth.from(f.getHasta())); m = m.plusMonths(1)) {
                List<FilaReporte> grupo = porMes.getOrDefault(m, List.of());
                etiquetas.add(MESES[m.getMonthValue() - 1] + " " + String.valueOf(m.getYear()).substring(2));
                todos.add((double) grupo.size());
                verificados.add((double) grupo.stream().filter(x -> x.estado() == EstadoSismo.VERIFICADO).count());
            }
        }
        int pico = indiceMaximo(todos);
        String lectura = filas.isEmpty() ? "Sin eventos en el periodo elegido."
                : "Pico de " + Grafico.numero(todos.get(pico)) + " sismo(s) en " + etiquetas.get(pico)
                + ". Los intervalos sin eventos se muestran en cero.";
        return new Grafico("evolucion", "Evolución de reportes sísmicos", "Sismos registrados y verificados por " + unidad,
                "line", false, unidad.equals("día") ? "Día" : "Mes", "Sismos",
                etiquetas, List.of(Serie.de("Registrados", todos, List.of(CATEGORICA.get(0))),
                        Serie.de("Verificados", verificados, List.of(CATEGORICA.get(1)))),
                List.of(), "Fecha del evento de sismos activos.", lectura);
    }

    private Grafico estados(List<FilaReporte> filas, String base) {
        Map<EstadoSismo, Long> conteo = filas.stream().collect(Collectors.groupingBy(FilaReporte::estado, Collectors.counting()));
        List<String> etiquetas = new ArrayList<>();
        List<Double> valores = new ArrayList<>();
        List<String> enlaces = new ArrayList<>();
        for (EstadoSismo e : EstadoSismo.values()) {
            etiquetas.add(e.getEtiqueta());
            valores.add((double) conteo.getOrDefault(e, 0L));
            enlaces.add(base + "&estado=" + e.name());
        }
        return new Grafico("estados", "Estado de revisión", "Distribución de los sismos por estado interno",
                "doughnut", false, "Estado", "Sismos", etiquetas,
                List.of(Serie.de("Sismos", valores, CATEGORICA)), enlaces,
                "Campo estado de la tabla sismo.", lecturaMayor(etiquetas, valores, "El estado con más sismos es"));
    }

    private Grafico departamentos(List<FilaReporte> filas, String base) {
        Map<String, Long> conteo = filas.stream().collect(Collectors.groupingBy(FilaReporte::departamento, Collectors.counting()));
        Map<String, String> codigo = filas.stream().collect(Collectors.toMap(FilaReporte::departamento,
                x -> x.ubigeo().substring(0, 2), (a, b) -> a));
        List<Map.Entry<String, Long>> orden = ordenar(conteo);
        List<String> etiquetas = new ArrayList<>();
        List<Double> valores = new ArrayList<>();
        List<String> colores = new ArrayList<>();
        List<String> enlaces = new ArrayList<>();
        for (int i = 0; i < Math.min(CATEGORIAS_VISIBLES, orden.size()); i++) {
            var e = orden.get(i);
            etiquetas.add(e.getKey());
            valores.add((double) e.getValue());
            colores.add(SERIE);
            enlaces.add(UriComponentsBuilder.fromUriString(base).replaceQueryParam("dep", codigo.get(e.getKey())).build().toUriString());
        }
        if (orden.size() > CATEGORIAS_VISIBLES) {
            long resto = orden.subList(CATEGORIAS_VISIBLES, orden.size()).stream().mapToLong(Map.Entry::getValue).sum();
            etiquetas.add("Otros (" + (orden.size() - CATEGORIAS_VISIBLES) + " dptos.)");
            valores.add((double) resto);
            colores.add(OTROS);
            enlaces.add("");
        }
        return new Grafico("departamentos", "Sismos por departamento", "Diez departamentos con más eventos y el resto agrupado",
                "bar", true, "Departamento", "Sismos", etiquetas, List.of(Serie.de("Sismos", valores, colores)), enlaces,
                "Departamento del ubigeo de cada sismo. Clic en una barra para ver sus sismos.", lecturaDepartamentos(orden, filas.size()));
    }

    private static String lecturaDepartamentos(List<Map.Entry<String, Long>> orden, int total) {
        if (orden.isEmpty()) {
            return "Sin eventos en el periodo elegido.";
        }
        var mayor = orden.getFirst();
        String texto = "«" + mayor.getKey() + "» concentra más eventos: " + mayor.getValue() + " ("
                + Math.round(mayor.getValue() * 100.0 / total) + " %).";
        if (orden.size() > CATEGORIAS_VISIBLES) {
            long resto = orden.subList(CATEGORIAS_VISIBLES, orden.size()).stream().mapToLong(Map.Entry::getValue).sum();
            texto += " Los " + (orden.size() - CATEGORIAS_VISIBLES) + " departamentos agrupados en «Otros» suman " + resto + ".";
        }
        return texto;
    }

    private Grafico magnitudes(List<FilaReporte> filas) {
        String[] rangos = {"Menor a 3.0", "3.0 – 3.9", "4.0 – 4.9", "5.0 – 5.9", "6.0 – 6.9", "7.0 o más"};
        double[] valores = new double[rangos.length];
        for (FilaReporte x : filas) {
            double m = x.magnitud().doubleValue();
            int i = m < 3 ? 0 : m < 4 ? 1 : m < 5 ? 2 : m < 6 ? 3 : m < 7 ? 4 : 5;
            valores[i]++;
        }
        List<Double> lista = Arrays.stream(valores).boxed().toList();
        return new Grafico("magnitud", "Distribución por magnitud", "Cantidad de sismos por rango de magnitud",
                "bar", false, "Rango de magnitud", "Sismos", List.of(rangos),
                List.of(Serie.de("Sismos", lista, List.of(SERIE))), List.of(),
                "Campo magnitud. La magnitud no equivale a intensidad ni confirma daños.",
                lecturaMayor(List.of(rangos), lista, "El rango más frecuente es"));
    }

    private Grafico profundidades(List<FilaReporte> filas) {
        List<String> etiquetas = List.of("Superficial (0–69 km)", "Intermedio (70–299 km)", "Profundo (300 km o más)");
        double[] valores = new double[3];
        for (FilaReporte x : filas) {
            double p = x.profundidadKm().doubleValue();
            valores[p < 70 ? 0 : p < 300 ? 1 : 2]++;
        }
        List<Double> lista = Arrays.stream(valores).boxed().toList();
        return new Grafico("profundidad", "Profundidad del foco", "Clasificación por profundidad del hipocentro",
                "doughnut", false, "Profundidad", "Sismos", etiquetas,
                List.of(Serie.de("Sismos", lista, CATEGORICA.subList(0, 3))), List.of(),
                "Campo profundidad_km. Rangos de referencia del USGS.",
                lecturaMayor(etiquetas, lista, "La profundidad predominante es"));
    }

    private Grafico alertas(List<FilaReporte> filas) {
        record Clave(String nombre, ColorAlerta color, int prioridad) {
        }
        Map<Clave, Long> conteo = filas.stream().collect(Collectors.groupingBy(
                x -> new Clave(x.alerta(), x.color(), x.prioridad() == null ? 0 : x.prioridad()), Collectors.counting()));
        List<Map.Entry<Clave, Long>> orden = conteo.entrySet().stream()
                .sorted(Comparator.comparingInt((Map.Entry<Clave, Long> e) -> e.getKey().prioridad())).toList();
        List<String> etiquetas = orden.stream().map(e -> e.getKey().nombre()).toList();
        List<Double> valores = orden.stream().map(e -> (double) e.getValue()).toList();
        List<String> colores = orden.stream().map(e -> COLOR_ALERTA.getOrDefault(e.getKey().color(), SERIE)).toList();
        return new Grafico("alertas", "Clasificación de alerta", "Sismos por tipo de alerta, de menor a mayor prioridad",
                "bar", false, "Tipo de alerta", "Sismos", etiquetas, List.of(Serie.de("Sismos", valores, colores)), List.of(),
                "Tabla sismo unida a tipo_alerta. El color corresponde al nivel del catálogo y la etiqueta lo nombra.",
                lecturaMayor(etiquetas, valores, "La clasificación más usada es"));
    }

    private Grafico sectores(List<FilaDano> reportes) {
        Map<SectorDano, Long> conteo = reportes.stream().collect(Collectors.groupingBy(FilaDano::sector, Collectors.counting()));
        List<Map.Entry<SectorDano, Long>> orden = Arrays.stream(SectorDano.values())
                .map(s -> Map.entry(s, conteo.getOrDefault(s, 0L)))
                .sorted(Map.Entry.<SectorDano, Long>comparingByValue().reversed().thenComparing(e -> e.getKey().ordinal())).toList();
        List<String> etiquetas = orden.stream().map(e -> e.getKey().getEtiqueta()).toList();
        List<Double> valores = orden.stream().map(e -> (double) e.getValue()).toList();
        return new Grafico("sectores", "Afectaciones por sector", "Reportes de daño registrados por sector",
                "bar", true, "Sector", "Reportes de daño", etiquetas,
                List.of(Serie.de("Reportes de daño", valores, List.of(SERIE))), List.of(),
                "Tablas reporte_dano y tipo_dano. Se cuentan reportes; no se suman personas, viviendas u otros bienes.",
                reportes.isEmpty() ? "Aún no hay daños reportados en el periodo." : lecturaMayor(etiquetas, valores, "El sector con más reportes es"));
    }

    private Grafico estaciones(List<FilaReporte> filas) {
        Map<String, Long> conteo = filas.stream().collect(Collectors.groupingBy(
                x -> x.estacionCodigo() == null ? "" : x.estacionCodigo() + " · " + x.estacionNombre(), Collectors.counting()));
        long sinEstacion = conteo.getOrDefault("", 0L);
        conteo.remove("");
        List<Map.Entry<String, Long>> orden = ordenar(conteo);
        List<String> etiquetas = new ArrayList<>();
        List<Double> valores = new ArrayList<>();
        List<String> colores = new ArrayList<>();
        for (int i = 0; i < Math.min(CATEGORIAS_VISIBLES - 2, orden.size()); i++) {
            etiquetas.add(orden.get(i).getKey());
            valores.add((double) orden.get(i).getValue());
            colores.add(SERIE);
        }
        if (orden.size() > CATEGORIAS_VISIBLES - 2) {
            etiquetas.add("Otras estaciones");
            valores.add((double) orden.subList(CATEGORIAS_VISIBLES - 2, orden.size()).stream().mapToLong(Map.Entry::getValue).sum());
            colores.add(SERIE);
        }
        if (sinEstacion > 0) {
            etiquetas.add("Sin estación vinculada");
            valores.add((double) sinEstacion);
            colores.add(OTROS);
        }
        long conEstacion = filas.size() - sinEstacion;
        return new Grafico("estaciones", "Sismos por estación de monitoreo", "Eventos vinculados a cada estación",
                "bar", true, "Estación", "Sismos", etiquetas, List.of(Serie.de("Sismos", valores, colores)), List.of(),
                "Relación sismo.estacion_id con la tabla estacion.",
                filas.isEmpty() ? "Sin eventos en el periodo elegido."
                        : conEstacion + " de " + filas.size() + " sismos (" + porcentaje(conEstacion, filas.size())
                        + " %) tienen una estación de monitoreo vinculada.");
    }

    private Grafico canales(List<FilaReporte> filas) {
        Map<CanalRecepcion, Long> conteo = filas.stream().collect(Collectors.groupingBy(FilaReporte::canal, Collectors.counting()));
        List<String> etiquetas = Arrays.stream(CanalRecepcion.values()).map(CanalRecepcion::getEtiqueta).toList();
        List<Double> valores = Arrays.stream(CanalRecepcion.values()).map(c -> (double) conteo.getOrDefault(c, 0L)).toList();
        return new Grafico("canales", "Canal de recepción", "Por dónde llegó cada reporte",
                "doughnut", false, "Canal", "Sismos", etiquetas, List.of(Serie.de("Sismos", valores, CATEGORICA.subList(0, 3))),
                List.of(), "Campo canal de la tabla sismo.", lecturaMayor(etiquetas, valores, "El canal más usado es"));
    }

    private Grafico dispersion(List<FilaReporte> filas) {
        List<Punto> puntos = filas.stream()
                .sorted(Comparator.comparing(FilaReporte::fechaHora).reversed()).limit(MAX_PUNTOS)
                .map(x -> new Punto(x.magnitud().doubleValue(), x.profundidadKm().doubleValue(),
                        x.codigo() + " · " + x.departamento()))
                .toList();
        String lectura = filas.isEmpty() ? "Sin eventos en el periodo elegido."
                : "Cada punto es un sismo" + (filas.size() > MAX_PUNTOS ? " (los " + MAX_PUNTOS + " más recientes)" : "")
                + ". Permite ubicar eventos fuertes y superficiales, los de mayor posible impacto.";
        return new Grafico("dispersion", "Magnitud frente a profundidad", "Relación entre magnitud y profundidad del foco",
                "scatter", false, "Magnitud", "Profundidad (km)", List.of(),
                List.of(new Serie("Sismos", List.of(), List.of(SERIE), puntos)), List.of(),
                "Campos magnitud y profundidad_km de la tabla sismo.", lectura);
    }

    /** Periodo elegido; si supera 400 días se muestran los 400 más recientes para mantener legibles las barras. */
    private static LocalDate inicioActividad(Panel f) {
        LocalDate limite = f.getHasta().minusDays(MAX_DIAS_ACTIVIDAD - 1L);
        return f.getDesde().isBefore(limite) ? limite : f.getDesde();
    }

    private Grafico actividad(Panel f, List<LocalDateTime> registros) {
        LocalDate desde = inicioActividad(f);
        Map<LocalDate, Long> porDia = registros.stream().collect(Collectors.groupingBy(LocalDateTime::toLocalDate, Collectors.counting()));
        List<String> etiquetas = new ArrayList<>();
        List<Double> valores = new ArrayList<>();
        DateTimeFormatter formato = DateTimeFormatter.ofPattern(desde.getYear() == f.getHasta().getYear() ? "dd/MM" : "dd/MM/yy");
        for (LocalDate d = desde; !d.isAfter(f.getHasta()); d = d.plusDays(1)) {
            etiquetas.add(d.format(formato));
            valores.add((double) porDia.getOrDefault(d, 0L));
        }
        long diasConRegistro = valores.stream().filter(v -> v > 0).count();
        return new Grafico("actividad", "Actividad diaria de registro", "Reportes creados por día en SISMO dentro del periodo elegido (HU31)",
                "bar", false, "Día de registro", "Reportes creados", etiquetas,
                List.of(Serie.de("Reportes creados", valores, List.of(SERIE))), List.of(),
                "Campo fecha_registro de la tabla sismo (cuándo se creó el reporte, no cuándo ocurrió el sismo); los días sin registros figuran con cero.",
                registros.isEmpty() ? "No se crearon reportes en SISMO dentro de este periodo."
                        : registros.size() + " reporte(s) creados en " + diasConRegistro + " día(s) con actividad. "
                        + "Una carga masiva aparece como un solo día con muchos registros.");
    }

    // ------------------------------------------------------------------ utilidades

    private static List<Map.Entry<String, Long>> ordenar(Map<String, Long> conteo) {
        return conteo.entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed().thenComparing(Map.Entry.comparingByKey())).toList();
    }

    private static int indiceMaximo(List<Double> valores) {
        int indice = 0;
        for (int i = 1; i < valores.size(); i++) {
            if (valores.get(i) > valores.get(indice)) {
                indice = i;
            }
        }
        return indice;
    }

    private static String lecturaMayor(List<String> etiquetas, List<Double> valores, String prefijo) {
        double total = valores.stream().mapToDouble(Double::doubleValue).sum();
        if (total == 0) {
            return "Sin eventos en el periodo elegido.";
        }
        int i = indiceMaximo(valores);
        return prefijo + " «" + etiquetas.get(i) + "»: " + Grafico.numero(valores.get(i))
                + " (" + Math.round(valores.get(i) * 100 / total) + " %).";
    }

    private static String promedio(List<FilaReporte> filas, Function<FilaReporte, BigDecimal> campo) {
        if (filas.isEmpty()) {
            return "—";
        }
        BigDecimal suma = filas.stream().map(campo).reduce(BigDecimal.ZERO, BigDecimal::add);
        return suma.divide(BigDecimal.valueOf(filas.size()), 2, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
    }

    private static long porcentaje(long parte, long total) {
        return total == 0 ? 0 : Math.round(parte * 100.0 / total);
    }

    /** Enlace al listado con el mismo periodo y filtros, para navegar desde un gráfico al detalle. */
    private static String enlaceSismos(Panel f) {
        UriComponentsBuilder b = UriComponentsBuilder.fromPath("/sismos")
                .queryParam("desde", f.getDesde())
                .queryParam("hasta", f.getHasta());
        if (!f.getDep().isEmpty()) {
            b.queryParam("dep", f.getDep());
        }
        if (f.getAlerta() != null) {
            b.queryParam("alerta", f.getAlerta());
        }
        return b.build().toUriString();
    }
}
