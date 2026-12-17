package pe.isil.sismos.dto;

import java.math.BigDecimal;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class EstacionForm {
    @NotBlank(message = "Ingresa el código de la estación.")
    @Size(max = 20, message = "El código admite hasta 20 caracteres.")
    @Pattern(regexp = "[A-Za-z0-9][A-Za-z0-9_-]*", message = "Usa letras, números, guiones o guiones bajos.")
    private String codigo;

    @NotBlank(message = "Ingresa el nombre de la estación.")
    @Size(max = 100, message = "El nombre admite hasta 100 caracteres.")
    private String nombre;

    private String departamento;
    private String provincia;

    @NotNull(message = "Selecciona el distrito.")
    private Long ubigeoId;

    @NotNull(message = "Ingresa la latitud.")
    @DecimalMin(value = "-90", message = "La latitud debe estar entre -90 y 90.")
    @DecimalMax(value = "90", message = "La latitud debe estar entre -90 y 90.")
    @Digits(integer = 2, fraction = 6, message = "Usa hasta seis decimales.")
    private BigDecimal latitud;

    @NotNull(message = "Ingresa la longitud.")
    @DecimalMin(value = "-180", message = "La longitud debe estar entre -180 y 180.")
    @DecimalMax(value = "180", message = "La longitud debe estar entre -180 y 180.")
    @Digits(integer = 3, fraction = 6, message = "Usa hasta seis decimales.")
    private BigDecimal longitud;
}
