package pe.isil.sismos.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import pe.isil.sismos.model.ColorAlerta;
import pe.isil.sismos.model.EstadoSismo;

/** Proyección de un sismo para calcular indicadores sin cargar entidades completas. */
public record FilaPanel(Long id, String codigo, LocalDateTime fechaHora, BigDecimal magnitud, EstadoSismo estado,
                        String ubigeo, String departamento, String alerta, ColorAlerta color, Integer prioridad) {
}
