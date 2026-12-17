package pe.isil.sismos.dto;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import lombok.Getter;
import lombok.Setter;

/** Resultado calculado del dashboard. Todo proviene de sismos y reportes de daño registrados. */
@Getter
@Setter
public class Panel {
    /** KPI con su valor y la ficha que explica qué mide y qué decisión apoya. */
    public record Indicador(String clave, String titulo, String valor, String unidad, String detalle, String tono,
                            String enlace, String mide, String calculo, String fuente, String decision) {
    }

    /** Barra de un gráfico: ancho relativo al máximo y porcentaje respecto del total. */
    public record Barra(String etiqueta, long valor, double ancho, double porcentaje, String enlace, String tono) {
    }

    /** Punto de la serie temporal; la altura es relativa al valor máximo de la serie. */
    public record Punto(String etiqueta, String descripcion, long valor, double altura) {
    }

    private LocalDate desde;
    private LocalDate hasta;
    private String dep = "";
    private String depNombre = "";
    private Long alerta;
    private String alertaNombre = "";
    private String periodo = "";
    private String aviso;
    private long total;
    private long umbralHoras;
    private String granularidad = "mes";
    private List<Indicador> indicadores = new ArrayList<>();
    private List<Punto> serie = new ArrayList<>();
    private long maximoSerie;
    private List<Barra> departamentos = new ArrayList<>();
    private List<Barra> estados = new ArrayList<>();
    private List<Barra> alertas = new ArrayList<>();
    private List<Barra> sectores = new ArrayList<>();
    private long totalReportesDano;
    private List<FilaPanel> atrasados = new ArrayList<>();
    private long totalAtrasados;

    public boolean isVacio() { return total == 0; }
}
