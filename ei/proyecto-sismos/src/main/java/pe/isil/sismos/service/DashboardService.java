package pe.isil.sismos.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.util.UriComponentsBuilder;
import pe.isil.sismos.dto.FilaDano;
import pe.isil.sismos.dto.FilaPanel;
import pe.isil.sismos.dto.FiltroPanel;
import pe.isil.sismos.dto.Panel;
import pe.isil.sismos.model.ColorAlerta;
import pe.isil.sismos.model.EstadoSismo;
import pe.isil.sismos.model.SectorDano;
import pe.isil.sismos.model.TipoAlerta;
import pe.isil.sismos.repository.ReporteDanoRepository;
import pe.isil.sismos.repository.SismoRepository;
import pe.isil.sismos.repository.TipoAlertaRepository;

/**
 * Indicadores del dashboard. Se calculan con los sismos activos y sus reportes de daño, aplicando
 * los filtros de periodo (fecha del evento), departamento y tipo de alerta.
 */
@Service
@Transactional(readOnly = true)
public class DashboardService {
    private static final String[] MESES = {"ene", "feb", "mar", "abr", "may", "jun", "jul", "ago", "sep", "oct", "nov", "dic"};
    private static final DateTimeFormatter DIA = DateTimeFormatter.ofPattern("dd/MM");
    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final int DIAS_MAXIMOS_SERIE_DIARIA = 62;
    private static final int DEPARTAMENTOS_VISIBLES = 8;

    private final SismoRepository sismos;
    private final ReporteDanoRepository danos;
    private final TipoAlertaRepository alertas;
    private final UbigeoService ubigeos;
    private final long umbralHoras;

    public DashboardService(SismoRepository sismos, ReporteDanoRepository danos, TipoAlertaRepository alertas,
                            UbigeoService ubigeos, @Value("${sismos.panel.umbral-pendiente-horas:24}") long umbralHoras) {
        this.sismos = sismos;
        this.danos = danos;
        this.alertas = alertas;
        this.ubigeos = ubigeos;
        this.umbralHoras = umbralHoras;
    }

    /**
     * Normaliza periodo, departamento y tipo de alerta. Lo comparten el panel y los reportes gráficos
     * para que ambos calculen sobre exactamente el mismo conjunto de sismos.
     */
    public Panel resolverFiltros(FiltroPanel f) {
        Panel panel = new Panel();
        LocalDate hoy = LocalDate.now(SismoService.LIMA);
        periodo(f, panel, hoy);
        panel.setDep(Validacion.limpiar(f.getDep()).matches("\\d{2}") ? f.getDep().trim() : "");
        panel.setDepNombre(panel.getDep().isEmpty() ? "" : ubigeos.nombreDepartamento(panel.getDep()));
        if (!panel.getDep().isEmpty() && panel.getDepNombre().isEmpty()) {
            panel.setDep("");
        }
        Optional<TipoAlerta> alerta = f.getAlerta() == null ? Optional.empty() : alertas.findById(f.getAlerta());
        panel.setAlerta(alerta.map(TipoAlerta::getId).orElse(null));
        panel.setAlertaNombre(alerta.map(TipoAlerta::getNombre).orElse(""));
        panel.setUmbralHoras(umbralHoras);
        return panel;
    }

    public Panel calcular(FiltroPanel f) {
        Panel panel = resolverFiltros(f);

        LocalDateTime inicio = panel.getDesde().atStartOfDay();
        LocalDateTime fin = panel.getHasta().plusDays(1).atStartOfDay();
        List<FilaPanel> filas = sismos.filasPanel(inicio, fin, panel.getDep(), panel.getAlerta());
        List<FilaDano> reportes = danos.filasPanel(inicio, fin, panel.getDep(), panel.getAlerta());
        long total = filas.size();
        panel.setTotal(total);
        panel.setTotalReportesDano(reportes.size());

        LocalDateTime limite = LocalDateTime.now(SismoService.LIMA).minusHours(umbralHoras);
        List<FilaPanel> atrasados = filas.stream()
                .filter(x -> x.estado() == EstadoSismo.PENDIENTE && x.fechaHora().isBefore(limite))
                .sorted(Comparator.comparing(FilaPanel::fechaHora)).toList();
        panel.setTotalAtrasados(atrasados.size());
        panel.setAtrasados(atrasados.stream().limit(8).toList());

        indicadores(panel, filas, reportes, atrasados.size());
        serie(panel, filas);
        departamentos(panel, filas);
        estados(panel, filas);
        alertas(panel, filas);
        sectores(panel, reportes);
        return panel;
    }

    private void periodo(FiltroPanel f, Panel panel, LocalDate hoy) {
        String atajo = Validacion.limpiar(f.getPeriodo());
        LocalDate desde = f.getDesde();
        LocalDate hasta = f.getHasta();
        switch (atajo) {
            case "30d" -> { desde = hoy.minusDays(29); hasta = hoy; }
            case "90d" -> { desde = hoy.minusDays(89); hasta = hoy; }
            case "12m" -> { desde = hoy.minusMonths(11).withDayOfMonth(1); hasta = hoy; }
            case "todo" -> {
                LocalDateTime primera = sismos.primeraFecha();
                desde = primera == null ? hoy.minusMonths(11).withDayOfMonth(1) : primera.toLocalDate();
                hasta = hoy;
            }
            default -> atajo = "";
        }
        if (desde == null) {
            desde = hoy.minusMonths(11).withDayOfMonth(1);
        }
        if (hasta == null) {
            hasta = hoy;
        }
        if (desde.isAfter(hasta)) {
            panel.setAviso("La fecha inicial era posterior a la final; se muestran los últimos 12 meses.");
            desde = hoy.minusMonths(11).withDayOfMonth(1);
            hasta = hoy;
            atajo = "12m";
        }
        if (f.getDesde() == null && f.getHasta() == null && atajo.isEmpty()) {
            atajo = "12m";
        }
        panel.setDesde(desde);
        panel.setHasta(hasta);
        panel.setPeriodo(atajo);
    }

    private void indicadores(Panel panel, List<FilaPanel> filas, List<FilaDano> reportes, long atrasados) {
        long total = filas.size();
        long distritos = filas.stream().map(FilaPanel::ubigeo).distinct().count();
        long departamentos = filas.stream().map(FilaPanel::departamento).distinct().count();
        long verificados = filas.stream().filter(x -> x.estado() == EstadoSismo.VERIFICADO).count();
        long altas = filas.stream().filter(x -> x.prioridad() != null && x.prioridad() >= 3).count();
        Set<Long> conDanos = reportes.stream().map(FilaDano::sismoId).collect(Collectors.toSet());
        Optional<FilaPanel> mayor = filas.stream().max(Comparator.comparing(FilaPanel::magnitud).thenComparing(FilaPanel::fechaHora));
        BigDecimal promedio = total == 0 ? BigDecimal.ZERO : filas.stream().map(FilaPanel::magnitud)
                .reduce(BigDecimal.ZERO, BigDecimal::add).divide(BigDecimal.valueOf(total), 2, RoundingMode.HALF_UP);
        String base = enlaceSismos(panel);

        List<Panel.Indicador> lista = new ArrayList<>();
        lista.add(new Panel.Indicador("registrados", "Sismos registrados", String.valueOf(total), "",
                total == 0 ? "Sin eventos en el periodo" : "En " + distritos + " distrito(s) de " + departamentos + " departamento(s)",
                "neutro", base,
                "Volumen de eventos sísmicos activos registrados en el periodo y filtros elegidos.",
                "Conteo de sismos activos cuya fecha del evento está dentro del periodo.",
                "Tabla sismo (activo = 1) unida a ubigeo y tipo_alerta.",
                "Dimensionar la carga de verificación y la asignación de operadores por zona."));
        lista.add(new Panel.Indicador("verificacion", "Tasa de verificación", porcentaje(verificados, total), "%",
                verificados + " de " + total + " reportes verificados",
                total > 0 && verificados * 100 / total < 50 ? "alerta" : "exito", base + "&estado=VERIFICADO",
                "Proporción de reportes marcados como Verificado por el usuario; estado interno, no certificación externa.",
                "Sismos en estado Verificado ÷ sismos registrados × 100.",
                "Campo estado de la tabla sismo.",
                "Reforzar el equipo de verificación si la tasa baja o los pendientes crecen."));
        lista.add(new Panel.Indicador("atrasados", "Pendientes atrasados", String.valueOf(atrasados), "",
                "Pendientes con más de " + umbralHoras + " h desde el evento", atrasados > 0 ? "peligro" : "exito",
                base + "&estado=PENDIENTE&orden=fecha&dir=asc",
                "Reportes que siguen en estado Pendiente después del umbral de atención.",
                "Sismos en estado Pendiente cuya fecha del evento supera " + umbralHoras + " h respecto de la hora actual de Lima.",
                "Campos estado y fecha_hora de la tabla sismo; umbral configurable en application.properties.",
                "Priorizar la revisión de los eventos más antiguos y evitar información desactualizada."));
        lista.add(new Panel.Indicador("magnitud", "Magnitud máxima", mayor.map(x -> x.magnitud().stripTrailingZeros().toPlainString()).orElse("—"), "",
                mayor.map(x -> "Promedio " + promedio.toPlainString() + " · " + x.codigo()).orElse("Sin eventos en el periodo"),
                mayor.filter(x -> x.magnitud().compareTo(new BigDecimal("6")) >= 0).isPresent() ? "peligro" : "neutro",
                base + "&orden=magnitud&dir=desc",
                "Mayor magnitud reportada y promedio del periodo; no mide intensidad ni confirma daños.",
                "Máximo y promedio de la magnitud de los sismos registrados.",
                "Campo magnitud de la tabla sismo.",
                "Localizar el reporte de mayor magnitud para consultar y revisar su información."));
        lista.add(new Panel.Indicador("altas", "Alertas altas", String.valueOf(altas), "",
                porcentaje(altas, total) + " % del total con alerta Alerta o Emergencia", altas > 0 ? "alerta" : "exito",
                base + "&orden=alerta&dir=desc",
                "Eventos clasificados con los niveles de mayor prioridad del catálogo.",
                "Sismos cuyo tipo de alerta tiene prioridad 3 o más (Alerta y Emergencia).",
                "Tabla sismo unida a tipo_alerta (campo prioridad).",
                "Priorizar la revisión de los reportes según su clasificación interna de alerta."));
        lista.add(new Panel.Indicador("danos", "Sismos con daños", String.valueOf(conDanos.size()), "",
                reportes.size() + " reporte(s) de daño · " + porcentaje(conDanos.size(), total) + " % de los sismos",
                conDanos.isEmpty() ? "neutro" : "alerta", base,
                "Eventos que ya tienen al menos una afectación documentada.",
                "Conteo de sismos distintos con uno o más registros en reporte_dano. El porcentaje del detalle divide ese conteo entre los sismos registrados y multiplica por 100.",
                "Tablas reporte_dano, sismo y tipo_dano.",
                "Localizar eventos con afectaciones reportadas y revisar su documentación, sin afirmar confirmación oficial."));
        panel.setIndicadores(lista);
    }

    private void serie(Panel panel, List<FilaPanel> filas) {
        long dias = ChronoUnit.DAYS.between(panel.getDesde(), panel.getHasta()) + 1;
        List<Panel.Punto> puntos = new ArrayList<>();
        if (dias <= DIAS_MAXIMOS_SERIE_DIARIA) {
            panel.setGranularidad("día");
            Map<LocalDate, Long> porDia = filas.stream().collect(Collectors.groupingBy(x -> x.fechaHora().toLocalDate(), Collectors.counting()));
            for (LocalDate d = panel.getDesde(); !d.isAfter(panel.getHasta()); d = d.plusDays(1)) {
                long valor = porDia.getOrDefault(d, 0L);
                puntos.add(new Panel.Punto(d.format(DIA), d.format(FECHA) + ": " + valor + " sismo(s)", valor, 0));
            }
        } else {
            panel.setGranularidad("mes");
            Map<YearMonth, Long> porMes = filas.stream().collect(Collectors.groupingBy(x -> YearMonth.from(x.fechaHora()), Collectors.counting()));
            for (YearMonth m = YearMonth.from(panel.getDesde()); !m.isAfter(YearMonth.from(panel.getHasta())); m = m.plusMonths(1)) {
                long valor = porMes.getOrDefault(m, 0L);
                String etiqueta = MESES[m.getMonthValue() - 1] + " " + String.valueOf(m.getYear()).substring(2);
                puntos.add(new Panel.Punto(etiqueta, MESES[m.getMonthValue() - 1] + " " + m.getYear() + ": " + valor + " sismo(s)", valor, 0));
            }
        }
        long maximo = puntos.stream().mapToLong(Panel.Punto::valor).max().orElse(0);
        panel.setMaximoSerie(maximo);
        panel.setSerie(puntos.stream().map(p -> new Panel.Punto(p.etiqueta(), p.descripcion(), p.valor(),
                maximo == 0 ? 0 : Math.max(p.valor() > 0 ? 3 : 0, p.valor() * 100.0 / maximo))).toList());
    }

    private void departamentos(Panel panel, List<FilaPanel> filas) {
        Map<String, Long> conteo = filas.stream().collect(Collectors.groupingBy(FilaPanel::departamento, Collectors.counting()));
        Map<String, String> codigoPorNombre = filas.stream()
                .collect(Collectors.toMap(FilaPanel::departamento, x -> x.ubigeo().substring(0, 2), (a, b) -> a));
        List<Map.Entry<String, Long>> ordenados = conteo.entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed().thenComparing(Map.Entry.comparingByKey())).toList();
        long total = filas.size();
        long maximo = ordenados.isEmpty() ? 0 : ordenados.getFirst().getValue();
        List<Panel.Barra> barras = new ArrayList<>();
        for (int i = 0; i < Math.min(DEPARTAMENTOS_VISIBLES, ordenados.size()); i++) {
            Map.Entry<String, Long> e = ordenados.get(i);
            String enlace = UriComponentsBuilder.fromUriString(enlaceSismos(panel)).replaceQueryParam("dep", codigoPorNombre.get(e.getKey())).build().toUriString();
            barras.add(new Panel.Barra(e.getKey(), e.getValue(), ancho(e.getValue(), maximo), pct(e.getValue(), total), enlace, "azul"));
        }
        if (ordenados.size() > DEPARTAMENTOS_VISIBLES) {
            long resto = ordenados.subList(DEPARTAMENTOS_VISIBLES, ordenados.size()).stream().mapToLong(Map.Entry::getValue).sum();
            int cantidad = ordenados.size() - DEPARTAMENTOS_VISIBLES;
            barras.add(new Panel.Barra("Otros " + cantidad + " departamento(s)", resto, ancho(resto, maximo), pct(resto, total), null, "gris"));
        }
        panel.setDepartamentos(barras);
    }

    private void estados(Panel panel, List<FilaPanel> filas) {
        Map<EstadoSismo, Long> conteo = filas.stream().collect(Collectors.groupingBy(FilaPanel::estado, Collectors.counting()));
        long total = filas.size();
        long maximo = conteo.values().stream().mapToLong(Long::longValue).max().orElse(0);
        String base = enlaceSismos(panel);
        panel.setEstados(Arrays.stream(EstadoSismo.values()).map(e -> {
            long valor = conteo.getOrDefault(e, 0L);
            return new Panel.Barra(e.getEtiqueta(), valor, ancho(valor, maximo), pct(valor, total),
                    base + "&estado=" + e.name(), e.name().toLowerCase(Locale.ROOT));
        }).toList());
    }

    private void alertas(Panel panel, List<FilaPanel> filas) {
        record Clave(String nombre, ColorAlerta color, Integer prioridad) {
        }
        Map<Clave, Long> conteo = filas.stream().collect(Collectors.groupingBy(x -> new Clave(x.alerta(), x.color(), x.prioridad()), Collectors.counting()));
        long total = filas.size();
        long maximo = conteo.values().stream().mapToLong(Long::longValue).max().orElse(0);
        panel.setAlertas(conteo.entrySet().stream()
                .sorted(Comparator.comparing((Map.Entry<Clave, Long> e) -> e.getKey().prioridad() == null ? 0 : e.getKey().prioridad()).reversed())
                .map(e -> new Panel.Barra(e.getKey().nombre(), e.getValue(), ancho(e.getValue(), maximo), pct(e.getValue(), total),
                        null, e.getKey().color().name()))
                .toList());
    }

    private void sectores(Panel panel, List<FilaDano> reportes) {
        Map<SectorDano, Long> conteo = reportes.stream().collect(Collectors.groupingBy(FilaDano::sector, Collectors.counting()));
        long total = reportes.size();
        long maximo = conteo.values().stream().mapToLong(Long::longValue).max().orElse(0);
        panel.setSectores(Arrays.stream(SectorDano.values())
                .map(s -> Map.entry(s, conteo.getOrDefault(s, 0L)))
                .sorted(Map.Entry.<SectorDano, Long>comparingByValue().reversed().thenComparing(e -> e.getKey().ordinal()))
                .map(e -> new Panel.Barra(e.getKey().getEtiqueta(), e.getValue(), ancho(e.getValue(), maximo), pct(e.getValue(), total), null, "sector"))
                .toList());
    }

    /** Enlace al listado de reportes con el mismo periodo y filtros del dashboard (navegación de detalle). */
    private static String enlaceSismos(Panel panel) {
        UriComponentsBuilder b = UriComponentsBuilder.fromPath("/sismos")
                .queryParam("desde", panel.getDesde())
                .queryParam("hasta", panel.getHasta());
        if (!panel.getDep().isEmpty()) {
            b.queryParam("dep", panel.getDep());
        }
        if (panel.getAlerta() != null) {
            b.queryParam("alerta", panel.getAlerta());
        }
        return b.build().toUriString();
    }

    private static String porcentaje(long parte, long total) {
        return total == 0 ? "0" : String.valueOf(Math.round(parte * 100.0 / total));
    }

    private static double pct(long parte, long total) {
        return total == 0 ? 0 : Math.round(parte * 1000.0 / total) / 10.0;
    }

    private static double ancho(long valor, long maximo) {
        return maximo == 0 ? 0 : Math.max(valor > 0 ? 2 : 0, Math.round(valor * 1000.0 / maximo) / 10.0);
    }
}
