package pe.isil.sismos.dto;

import java.time.LocalDate;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import lombok.Getter;
import lombok.Setter;

/** Parámetros GET del listado de reportes: filtros, orden y página. */
@Getter
@Setter
public class FiltroSismos {
    public static final List<Integer> TAMANOS = List.of(10, 25, 50, 100);
    public static final String POR_REVISAR = "POR_REVISAR";

    private String q = "";
    private String estado = "";
    private String dep = "";
    private Long alerta;
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate desde;
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate hasta;
    private String orden = "fecha";
    private String dir = "desc";
    private int page = 0;
    private int size = 25;

    public boolean isFiltrado() {
        return !q.isBlank() || !estado.isBlank() || !dep.isBlank() || alerta != null || desde != null || hasta != null;
    }
}
