package pe.isil.sismos.model;

import java.math.BigDecimal;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "estacion")
public class Estacion extends CatalogoMaestro {
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ubigeo_id", nullable = false)
    private Ubigeo ubigeo;

    @Column(nullable = false, precision = 9, scale = 6)
    private BigDecimal latitud;

    @Column(nullable = false, precision = 9, scale = 6)
    private BigDecimal longitud;
}
