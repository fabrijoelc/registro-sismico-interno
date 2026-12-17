package pe.isil.sismos.service;

import java.time.LocalDateTime;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import pe.isil.sismos.dto.ReporteDanoForm;
import pe.isil.sismos.model.*;
import pe.isil.sismos.repository.ReporteDanoRepository;
import pe.isil.sismos.repository.TipoDanoRepository;

@Service
@Transactional(readOnly = true)
public class ReporteDanoService {
    private final SismoService sismos;
    private final TipoDanoRepository tipos;
    private final ReporteDanoRepository reportes;
    private final Validacion validacion;
    private final BitacoraService bitacora;

    public ReporteDanoService(SismoService s, TipoDanoRepository t, ReporteDanoRepository r, Validacion v, BitacoraService b) {
        sismos = s;
        tipos = t;
        reportes = r;
        validacion = v;
        bitacora = b;
    }

    public List<ReporteDano> listar(Long sismoId) {
        sismos.obtener(sismoId);
        return reportes.findBySismoIdOrderByFechaRegistroDescIdDesc(sismoId);
    }

    @PreAuthorize("hasAnyRole('ADMIN','OPERADOR')")
    @Transactional
    public ReporteDano registrar(Long sismoId, ReporteDanoForm form) {
        ReporteDano dano = aplicar(sismoId, form);
        bitacora.registrar(AccionBitacora.ALTA, "REPORTE_DANO", dano.getSismo().getCodigo(),
                dano.getTipoDano().getNombre() + " · cantidad " + dano.getCantidadAfectada());
        return dano;
    }

    /** Alta desde carga masiva: mismas reglas; la carga completa se registra una vez en la bitácora. */
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public ReporteDano registrarImportado(Long sismoId, ReporteDanoForm form) {
        return aplicar(sismoId, form);
    }

    private ReporteDano aplicar(Long sismoId, ReporteDanoForm form) {
        form.setDescripcion(Validacion.limpiar(form.getDescripcion()));
        validacion.comprobar(form);
        Sismo s = sismos.obtener(sismoId);
        TipoDano tipo = tipos.findById(form.getTipoDanoId()).filter(CatalogoMaestro::isActivo)
                .orElseThrow(() -> new ReglaNegocioException("tipoDanoId", "Selecciona un tipo de daño activo del catálogo."));
        ReporteDano dano = new ReporteDano();
        dano.setSismo(s);
        dano.setTipoDano(tipo);
        dano.setCantidadAfectada(form.getCantidadAfectada());
        dano.setDescripcion(form.getDescripcion());
        dano.setFechaRegistro(LocalDateTime.now(SismoService.LIMA));
        dano.setRegistradoPor(UsuarioActual.nombre());
        return reportes.saveAndFlush(dano);
    }
}
