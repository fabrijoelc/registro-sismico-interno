package pe.isil.sismos.dto;

import pe.isil.sismos.model.Importacion;

/** Conteos del catálogo de ubigeos y última carga del archivo oficial. */
public record ResumenUbigeos(long distritos, long provincias, long departamentos, long activos, long inactivos,
                             long conNota, Importacion ultimaCarga) {

    public boolean isCargado() { return distritos > 0; }

    /** Cobertura: distritos en la base respecto de las filas del último archivo oficial aceptado. */
    public int getCobertura() {
        if (ultimaCarga == null || ultimaCarga.getFilasLeidas() == 0) {
            return 0;
        }
        return (int) Math.min(100, Math.floor(distritos * 100.0 / ultimaCarga.getFilasLeidas()));
    }
}
