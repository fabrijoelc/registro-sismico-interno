package pe.isil.sismos.dto;

import java.util.ArrayList;
import java.util.List;
import lombok.Getter;
import lombok.Setter;

/** Resultado del módulo de reportes gráficos: filtros aplicados, resumen y gráficos. */
@Getter
@Setter
public class ReporteGrafico {
    public record Resumen(String titulo, String valor, String detalle) {
    }

    private Panel filtros;
    private long total;
    private List<Resumen> resumen = new ArrayList<>();
    private List<Grafico> graficos = new ArrayList<>();

    public boolean isVacio() { return total == 0; }
}
