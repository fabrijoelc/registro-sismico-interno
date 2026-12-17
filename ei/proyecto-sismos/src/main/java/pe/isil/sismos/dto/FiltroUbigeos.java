package pe.isil.sismos.dto;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class FiltroUbigeos {
    private String q = "";
    private String dep = "";
    private String prov = "";
    private String region = "";
    private String estado = "";
    private String orden = "codigo";
    private String dir = "asc";
    private int page = 0;
    private int size = 25;

    public boolean isFiltrado() {
        return !q.isBlank() || !dep.isBlank() || !prov.isBlank() || !region.isBlank() || !estado.isBlank();
    }
}
