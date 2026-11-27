package pe.isil.sismos.model;

import java.util.Arrays;
import java.util.Optional;

/** Región natural según las columnas COD_ REG_NAT y REGION NATURAL del archivo oficial de ubigeos. */
public enum RegionNatural {
    COSTA(1, "COSTA", "Costa"),
    SIERRA(2, "SIERRA", "Sierra"),
    SELVA_ALTA(3, "SELVA ALTA", "Selva alta"),
    SELVA_BAJA(4, "SELVA BAJA", "Selva baja");

    private final int codigo;
    private final String nombreArchivo;
    private final String etiqueta;

    RegionNatural(int codigo, String nombreArchivo, String etiqueta) {
        this.codigo = codigo;
        this.nombreArchivo = nombreArchivo;
        this.etiqueta = etiqueta;
    }

    public int getCodigo() { return codigo; }
    public String getNombreArchivo() { return nombreArchivo; }
    public String getEtiqueta() { return etiqueta; }

    /** Solo acepta la combinación exacta de código y nombre publicada en el archivo. */
    public static Optional<RegionNatural> desdeArchivo(String codigo, String nombre) {
        return Arrays.stream(values())
                .filter(r -> String.valueOf(r.codigo).equals(codigo) && r.nombreArchivo.equals(nombre))
                .findFirst();
    }

    @Override
    public String toString() { return etiqueta; }
}
