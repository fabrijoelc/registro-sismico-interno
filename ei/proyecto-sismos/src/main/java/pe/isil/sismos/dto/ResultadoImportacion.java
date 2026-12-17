package pe.isil.sismos.dto;

import pe.isil.sismos.model.TipoImportacion;

/** Resultado visible después de una carga aceptada. */
public record ResultadoImportacion(TipoImportacion tipo, String archivo, String codificacion, String sha256,
                                   int total, int importados, int omitidos, int notas, int blancos,
                                   long departamentos, long provincias) {

    public String getTipo() { return tipo.name(); }
    public String getEtiqueta() { return tipo.getEtiqueta(); }
    public int getTotal() { return total; }
    public int getImportados() { return importados; }
    public int getOmitidos() { return omitidos; }

    /** Porcentaje del archivo disponible en la base después de la carga. */
    public int getCobertura() {
        return total == 0 ? 0 : (int) Math.floor((importados + omitidos) * 100.0 / total);
    }
}
