package pe.isil.sismos.dto;

import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
import lombok.Getter;
import lombok.Setter;

/** Filtros del dashboard: periodo, ubicación geográfica (departamento) y nivel de alerta. */
@Getter
@Setter
public class FiltroPanel {
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate desde;
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate hasta;
    private String dep = "";
    private Long alerta;
    /** Atajo de periodo: 30d, 90d, 12m o todo. */
    private String periodo = "";
}
