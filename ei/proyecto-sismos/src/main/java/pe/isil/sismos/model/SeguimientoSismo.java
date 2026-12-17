package pe.isil.sismos.model;

import java.time.LocalDateTime;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;

@Getter
@Entity
@Table(name = "seguimiento_sismo")
public class SeguimientoSismo {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "sismo_id", nullable = false)
    private Sismo sismo;

    @Enumerated(EnumType.STRING)
    @Column(name = "estado_anterior", length = 20)
    private EstadoSismo estadoAnterior;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EstadoSismo estado;

    @Column(nullable = false, length = 500)
    private String nota;

    @Column(nullable = false, length = 50)
    private String autor;

    @Column(nullable = false)
    private LocalDateTime fecha;

    protected SeguimientoSismo() {}

    public SeguimientoSismo(Sismo sismo, EstadoSismo estadoAnterior, String nota, String autor, LocalDateTime fecha) {
        this.sismo = sismo;
        this.estadoAnterior = estadoAnterior;
        this.estado = sismo.getEstado();
        this.nota = nota;
        this.autor = autor;
        this.fecha = fecha;
    }
}
