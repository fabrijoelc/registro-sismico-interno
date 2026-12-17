package pe.isil.sismos.web;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import pe.isil.sismos.dto.Grafico;
import pe.isil.sismos.dto.Panel;

/** Convierte las series ya calculadas por el panel en definiciones de Chart.js (mismos datos, otra vista). */
final class PanelGraficos {
    private static final String SERIE = "#257de0";
    private static final String OTROS = "#9aa7b1";
    private static final Map<String, String> ALERTA = Map.of("VERDE", "#0aac23", "AMARILLO", "#fbb315",
            "NARANJA", "#f18a59", "ROJO", "#dc3c3d");

    private PanelGraficos() { }

    static List<Grafico> de(Panel p) {
        List<Grafico> lista = new ArrayList<>();
        lista.add(new Grafico("panel-serie", "Eventos a lo largo del tiempo",
                "Sismos por " + p.getGranularidad() + " · " + p.getTotal() + " en el periodo", "bar", false,
                p.getGranularidad().equals("día") ? "Día" : "Mes", "Sismos",
                p.getSerie().stream().map(Panel.Punto::etiqueta).toList(),
                List.of(Grafico.Serie.de("Sismos", p.getSerie().stream().map(x -> (double) x.valor()).toList(), List.of(SERIE))),
                List.of(), "Fecha del evento y sismos activos. Los intervalos sin eventos se representan con cero.",
                p.getTotal() == 0 ? "Sin eventos en el periodo." : "Máximo de " + p.getMaximoSerie() + " sismo(s) en un "
                        + p.getGranularidad() + "."));
        lista.add(barras("panel-departamentos", "Eventos por departamento", "Ocho principales y el resto agrupado",
                "Departamento", p.getDepartamentos(), true,
                "Departamento del ubigeo asociado a cada sismo. Clic en una barra para ver sus reportes."));
        List<Panel.Barra> alertas = p.getAlertas();
        lista.add(new Grafico("panel-alertas", "Clasificación de alerta", "Sismos por tipo de alerta asignado",
                "bar", false, "Tipo de alerta", "Sismos", alertas.stream().map(Panel.Barra::etiqueta).toList(),
                List.of(Grafico.Serie.de("Sismos", alertas.stream().map(x -> (double) x.valor()).toList(),
                        alertas.stream().map(x -> ALERTA.getOrDefault(x.tono(), SERIE)).toList())),
                List.of(), "Tabla sismo unida a tipo_alerta; ordenado de mayor a menor prioridad.",
                p.getTotal() == 0 ? "Sin eventos en el periodo." : "El color sigue el nivel del catálogo y la etiqueta lo nombra."));
        return lista;
    }

    private static Grafico barras(String clave, String titulo, String subtitulo, String eje, List<Panel.Barra> barras,
                                  boolean horizontal, String fuente) {
        return new Grafico(clave, titulo, subtitulo, "bar", horizontal, eje, "Sismos",
                barras.stream().map(Panel.Barra::etiqueta).toList(),
                List.of(Grafico.Serie.de("Sismos", barras.stream().map(x -> (double) x.valor()).toList(),
                        barras.stream().map(x -> "gris".equals(x.tono()) ? OTROS : SERIE).toList())),
                barras.stream().map(x -> x.enlace() == null ? "" : x.enlace()).toList(), fuente,
                barras.isEmpty() ? "Sin datos para comparar." : "Concentra más eventos «" + barras.getFirst().etiqueta()
                        + "»: " + barras.getFirst().valor() + " (" + barras.getFirst().porcentaje() + " %).");
    }
}
