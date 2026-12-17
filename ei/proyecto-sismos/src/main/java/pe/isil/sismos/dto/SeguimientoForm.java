package pe.isil.sismos.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;
import pe.isil.sismos.model.EstadoSismo;

@Getter
@Setter
public class SeguimientoForm {
    @NotNull(message = "Selecciona el estado de revisión.")
    private EstadoSismo estado;

    @NotBlank(message = "Escribe una nota de seguimiento.")
    @Size(max = 500, message = "La nota admite hasta 500 caracteres.")
    private String nota;
}
