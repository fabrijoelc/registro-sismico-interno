package pe.isil.sismos.service;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.isil.sismos.model.EstadoSismo;
import pe.isil.sismos.model.SeguimientoSismo;
import pe.isil.sismos.model.Sismo;
import pe.isil.sismos.repository.SeguimientoSismoRepository;
import pe.isil.sismos.repository.SismoRepository;

/**
 * Bandeja de seguimiento de eventos (HU17, HU60): reúne los sismos que aún requieren revisión, del más
 * antiguo al más reciente, y la actividad reciente registrada por los usuarios.
 */
@Service
@Transactional(readOnly = true)
public class SeguimientoService {
    public static final Set<EstadoSismo> ABIERTOS = Set.of(EstadoSismo.PENDIENTE, EstadoSismo.EN_VERIFICACION);

    public record Resumen(long pendientes, long enVerificacion, long atrasados, long cambiosHoy, long umbralHoras) {
        public long getAbiertos() { return pendientes + enVerificacion; }
    }

    private final SismoRepository sismos;
    private final SeguimientoSismoRepository seguimiento;
    private final long umbralHoras;

    public SeguimientoService(SismoRepository sismos, SeguimientoSismoRepository seguimiento,
                              @Value("${sismos.panel.umbral-pendiente-horas:24}") long umbralHoras) {
        this.sismos = sismos;
        this.seguimiento = seguimiento;
        this.umbralHoras = umbralHoras;
    }

    public Resumen resumen() {
        LocalDateTime ahora = LocalDateTime.now(SismoService.LIMA);
        return new Resumen(
                sismos.countByActivoTrueAndEstado(EstadoSismo.PENDIENTE),
                sismos.countByActivoTrueAndEstado(EstadoSismo.EN_VERIFICACION),
                sismos.countByActivoTrueAndEstadoAndFechaHoraBefore(EstadoSismo.PENDIENTE, ahora.minusHours(umbralHoras)),
                seguimiento.cambiosDesde(LocalDate.now(SismoService.LIMA).atStartOfDay()),
                umbralHoras);
    }

    /** Cola paginada: «abiertos» incluye Pendiente y En verificación; excluye verificados y descartados. */
    public Page<Sismo> cola(String vista, int pagina, int tamano) {
        Set<EstadoSismo> estados = switch (vista) {
            case "PENDIENTE" -> Set.of(EstadoSismo.PENDIENTE);
            case "EN_VERIFICACION" -> Set.of(EstadoSismo.EN_VERIFICACION);
            default -> ABIERTOS;
        };
        Sort orden = Sort.by(Sort.Direction.ASC, "fechaHora").and(Sort.by("id"));
        Page<Sismo> resultado = sismos.findByActivoTrueAndEstadoIn(estados, PageRequest.of(pagina, tamano, orden));
        int ultima = Math.max(0, resultado.getTotalPages() - 1);
        return pagina > ultima ? sismos.findByActivoTrueAndEstadoIn(estados, PageRequest.of(ultima, tamano, orden)) : resultado;
    }

    public List<SeguimientoSismo> actividadReciente() {
        return seguimiento.recientes(PageRequest.of(0, 15));
    }

    public boolean atrasado(Sismo s) {
        return s.getEstado() == EstadoSismo.PENDIENTE
                && s.getFechaHora().isBefore(LocalDateTime.now(SismoService.LIMA).minusHours(umbralHoras));
    }

    /** Antigüedad legible desde la fecha del evento: «hace 3 d», «hace 5 h», «hace 12 min». */
    public String antiguedad(Sismo s) {
        Duration d = Duration.between(s.getFechaHora(), LocalDateTime.now(SismoService.LIMA));
        if (d.isNegative()) {
            return "reciente";
        }
        if (d.toDays() > 0) {
            return "hace " + d.toDays() + " d";
        }
        if (d.toHours() > 0) {
            return "hace " + d.toHours() + " h";
        }
        return "hace " + Math.max(1, d.toMinutes()) + " min";
    }
}
