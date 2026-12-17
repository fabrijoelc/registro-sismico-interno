package pe.isil.sismos.dto;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * Definición de un gráfico calculado en el servidor. La vista lo serializa a JSON para Chart.js y
 * además muestra la misma información como tabla, de modo que los valores no dependen solo del color.
 *
 * @param tipo bar, line, doughnut o scatter
 * @param enlaces ruta interna por categoría (opcional) para abrir el listado filtrado al hacer clic
 * @param lectura frase que resume el hallazgo principal del gráfico
 */
@JsonIgnoreProperties({"columnas", "filas", "total", "vacio"})
public record Grafico(String clave, String titulo, String subtitulo, String tipo, boolean horizontal,
                      String ejeX, String ejeY, List<String> etiquetas, List<Serie> series,
                      List<String> enlaces, String fuente, String lectura) {

    /** Serie de valores. En los gráficos de dispersión se usan los puntos en lugar de los valores. */
    public record Serie(String nombre, List<Double> valores, List<String> colores, List<Punto> puntos) {
        public static Serie de(String nombre, List<Double> valores, List<String> colores) {
            return new Serie(nombre, valores, colores, List.of());
        }
    }

    public record Punto(double x, double y, String etiqueta) {
    }

    public record Fila(String etiqueta, List<String> valores) {
    }

    public boolean isVacio() {
        return series.stream().allMatch(s -> s.puntos().isEmpty() && s.valores().stream().allMatch(v -> v == null || v == 0));
    }

    public double getTotal() {
        return series.isEmpty() ? 0 : series.getFirst().valores().stream().mapToDouble(Double::doubleValue).sum();
    }

    /** Encabezados de la tabla equivalente. */
    public List<String> getColumnas() {
        List<String> columnas = new ArrayList<>();
        if (tipo.equals("scatter")) {
            columnas.addAll(List.of("Evento", ejeX, ejeY));
            return columnas;
        }
        columnas.add(ejeX);
        series.forEach(s -> columnas.add(s.nombre()));
        if (series.size() == 1 && !tipo.equals("line")) {
            columnas.add("% del total");
        }
        return columnas;
    }

    /** Filas de la tabla equivalente; en dispersión, los quince eventos de mayor magnitud. */
    public List<Fila> getFilas() {
        List<Fila> filas = new ArrayList<>();
        if (tipo.equals("scatter")) {
            series.getFirst().puntos().stream()
                    .sorted(Comparator.comparingDouble(Punto::x).reversed()).limit(15)
                    .forEach(p -> filas.add(new Fila(p.etiqueta(), List.of(numero(p.x()), numero(p.y())))));
            return filas;
        }
        double total = getTotal();
        for (int i = 0; i < etiquetas.size(); i++) {
            List<String> valores = new ArrayList<>();
            for (Serie s : series) {
                valores.add(numero(s.valores().get(i)));
            }
            if (series.size() == 1 && !tipo.equals("line")) {
                double v = series.getFirst().valores().get(i);
                valores.add(total == 0 ? "0 %" : String.format(Locale.ROOT, "%.1f %%", v * 100 / total));
            }
            filas.add(new Fila(etiquetas.get(i), valores));
        }
        return filas;
    }

    public static String numero(double v) {
        return v == Math.rint(v) ? String.valueOf((long) v) : String.format(Locale.ROOT, "%.2f", v);
    }
}
