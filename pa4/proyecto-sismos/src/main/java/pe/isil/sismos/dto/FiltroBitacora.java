package pe.isil.sismos.dto;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class FiltroBitacora {
    private String usuario = "";
    private String accion = "";
    private String q = "";
    private String dir = "desc";
    private int page = 0;
    private int size = 25;

    public boolean isFiltrado() {
        return !usuario.isBlank() || !accion.isBlank() || !q.isBlank();
    }
}
