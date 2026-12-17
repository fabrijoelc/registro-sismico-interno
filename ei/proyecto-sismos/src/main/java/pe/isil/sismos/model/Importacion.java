package pe.isil.sismos.model;

import java.time.LocalDateTime;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

/** Historial de cargas aceptadas. Permite demostrar qué archivo se cargó, por quién y con qué resultado. */
@Getter
@Setter
@Entity
@Table(name = "importacion")
public class Importacion {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private LocalDateTime fecha;

    @Column(nullable = false, length = 50)
    private String usuario;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TipoImportacion tipo;

    @Column(nullable = false, length = 200)
    private String archivo;

    @Column(nullable = false, length = 64)
    private String sha256;

    @Column(nullable = false, length = 40)
    private String codificacion;

    @Column(name = "filas_leidas", nullable = false)
    private int filasLeidas;

    @Column(name = "registros_nuevos", nullable = false)
    private int registrosNuevos;

    @Column(name = "registros_existentes", nullable = false)
    private int registrosExistentes;

    @Column(nullable = false)
    private int notas;

    /** Porcentaje del archivo que quedó disponible en la base (nuevos + ya existentes). */
    public int getCobertura() {
        return filasLeidas == 0 ? 0 : (int) Math.floor((registrosNuevos + registrosExistentes) * 100.0 / filasLeidas);
    }
}
