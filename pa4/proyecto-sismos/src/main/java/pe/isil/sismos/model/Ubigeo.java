package pe.isil.sismos.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

/**
 * Distrito del archivo oficial UBIGEOS_2022_1891_distritos.csv.
 * Conserva las siete columnas: IDDIST (codigo), NOMBDEP, NOMBPROV, NOMBDIST (nombre),
 * NOM_CAPITAL (LEGAL), COD_ REG_NAT y REGION NATURAL. La nota al pie se guarda junto a la capital.
 */
@Getter
@Setter
@Entity
@Table(name = "ubigeo")
public class Ubigeo extends CatalogoMaestro {

    @Column(nullable = false, length = 60)
    private String departamento;

    @Column(nullable = false, length = 60)
    private String provincia;

    @Column(length = 100)
    private String capital;

    @Column(length = 250)
    private String nota;

    @Enumerated(EnumType.STRING)
    @Column(name = "region_natural", nullable = false, length = 12)
    private RegionNatural regionNatural;

    public String getCodigoDepartamento() {
        return getCodigo() != null && getCodigo().length() >= 2 ? getCodigo().substring(0, 2) : "";
    }

    public String getCodigoProvincia() {
        return getCodigo() != null && getCodigo().length() >= 4 ? getCodigo().substring(0, 4) : "";
    }

    /** Texto completo para listados: distrito, provincia y departamento. */
    public String getUbicacion() {
        return getNombre() + ", " + provincia + ", " + departamento;
    }
}
