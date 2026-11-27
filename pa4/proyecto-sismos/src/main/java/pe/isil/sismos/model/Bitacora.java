package pe.isil.sismos.model;

import java.time.LocalDateTime;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

/** Registro de acciones: quién hizo qué, sobre qué registro y cuándo. */
@Getter
@Setter
@Entity
@Table(name = "bitacora")
public class Bitacora {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private LocalDateTime fecha;

    @Column(nullable = false, length = 50)
    private String usuario;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private AccionBitacora accion;

    @Column(nullable = false, length = 30)
    private String entidad;

    @Column(length = 60)
    private String referencia;

    @Column(length = 500)
    private String detalle;
}
