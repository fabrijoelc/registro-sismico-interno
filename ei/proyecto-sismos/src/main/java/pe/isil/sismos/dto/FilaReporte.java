package pe.isil.sismos.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import pe.isil.sismos.model.CanalRecepcion;
import pe.isil.sismos.model.ColorAlerta;
import pe.isil.sismos.model.EstadoSismo;

/** Proyección de un sismo activo con los campos que agrupan los reportes gráficos. */
public record FilaReporte(Long id, String codigo, LocalDateTime fechaHora, LocalDateTime fechaRegistro,
                          BigDecimal magnitud, BigDecimal profundidadKm, EstadoSismo estado, CanalRecepcion canal,
                          String ubigeo, String departamento, String alerta, ColorAlerta color, Integer prioridad,
                          String estacionCodigo, String estacionNombre) {
}
