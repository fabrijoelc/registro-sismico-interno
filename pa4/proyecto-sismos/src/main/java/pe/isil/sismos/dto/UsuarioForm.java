package pe.isil.sismos.dto;

import jakarta.validation.constraints.*;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class UsuarioForm {
    @NotBlank(message = "Ingresa el usuario.")
    @Pattern(regexp = "[a-zA-Z0-9._-]{4,30}", message = "Usa de 4 a 30 letras, números, puntos, guiones o guiones bajos.")
    private String username;

    @NotBlank(message = "Ingresa el nombre de la persona.")
    @Size(max = 100, message = "El nombre admite hasta 100 caracteres.")
    private String nombre;

    @NotBlank(message = "Selecciona un rol para la cuenta.")
    @Pattern(regexp = "OPERADOR|LECTOR", message = "Las cuentas nuevas solo pueden ser de Operador o Lector.")
    private String rol = "OPERADOR";

    @NotBlank(message = "Ingresa una contraseña.")
    @Size(min = 8, max = 64, message = "La contraseña debe tener entre 8 y 64 caracteres.")
    private String password;

    @NotBlank(message = "Repite la contraseña.")
    private String confirmacion;
}
