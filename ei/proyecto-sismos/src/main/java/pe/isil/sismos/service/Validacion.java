package pe.isil.sismos.service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import jakarta.validation.Validator;
import org.springframework.stereotype.Component;

@Component
public class Validacion {
    public static final List<Integer> TAMANOS_PAGINA = List.of(10, 25, 50, 100);
    private final Validator validator;

    public Validacion(Validator validator) {
        this.validator = validator;
    }

    /** Ejecuta Bean Validation también cuando el servicio se llama sin pasar por un formulario. */
    public void comprobar(Object form) {
        Map<String, String> errores = new LinkedHashMap<>();
        validator.validate(form).forEach(v -> errores.putIfAbsent(v.getPropertyPath().toString(), v.getMessage()));
        if (!errores.isEmpty()) {
            throw new ReglaNegocioException(errores);
        }
    }

    public static String limpiar(String s) {
        return s == null ? "" : s.trim();
    }

    public static String codigo(String s) {
        return limpiar(s).toUpperCase(Locale.ROOT);
    }

    /** Mayúsculas y espacios simples, como en el archivo oficial de ubigeos. */
    public static String nombreOficial(String s) {
        return limpiar(s).replaceAll("\\s+", " ").toUpperCase(Locale.ROOT);
    }

    public static <E extends Enum<E>> E valor(Class<E> tipo, String valor, String campo) {
        try {
            return Enum.valueOf(tipo, limpiar(valor));
        } catch (Exception e) {
            throw new ReglaNegocioException(campo, "Selecciona un valor válido para " + campo + ".");
        }
    }

    /** Solo se aceptan los tamaños ofrecidos en la interfaz; cualquier otro vuelve a 25. */
    public static int tamanoPagina(int size) {
        return TAMANOS_PAGINA.contains(size) ? size : 25;
    }
}
