package pe.isil.sismos.service;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.isil.sismos.dto.CatalogoForm;
import pe.isil.sismos.model.*;
import pe.isil.sismos.repository.*;

/** Mantenimiento de los tres maestros. Crear, editar y cambiar estado son acciones del administrador. */
@Service
@Transactional(readOnly = true)
public class CatalogoService {
    private final UbigeoRepository ubigeos;
    private final TipoAlertaRepository alertas;
    private final TipoDanoRepository danos;
    private final SismoRepository sismos;
    private final ReporteDanoRepository reportes;
    private final EstacionRepository estaciones;
    private final Validacion validacion;
    private final BitacoraService bitacora;

    public CatalogoService(UbigeoRepository u, TipoAlertaRepository a, TipoDanoRepository d, SismoRepository s,
                           ReporteDanoRepository r, EstacionRepository estaciones, Validacion v, BitacoraService b) {
        ubigeos = u;
        alertas = a;
        danos = d;
        sismos = s;
        reportes = r;
        this.estaciones = estaciones;
        validacion = v;
        bitacora = b;
    }

    public List<? extends CatalogoMaestro> listar(String tipo) {
        return switch (tipo) {
            case "alertas" -> alertas.findAllByOrderByPrioridadAscCodigoAsc();
            case "danos" -> danos.findAllByOrderByCodigoAsc();
            case "ubigeos" -> ubigeos.findAll(org.springframework.data.domain.Sort.by("codigo"));
            default -> throw desconocido();
        };
    }

    public CatalogoMaestro obtener(String tipo, Long id) {
        return switch (tipo) {
            case "ubigeos" -> ubigeos.findById(id).orElseThrow(this::falta);
            case "alertas" -> alertas.findById(id).orElseThrow(this::falta);
            case "danos" -> danos.findById(id).orElseThrow(this::falta);
            default -> throw desconocido();
        };
    }

    public List<TipoAlerta> alertasActivas() {
        return alertas.findByEstadoOrderByPrioridadAsc(EstadoMaestro.ACTIVO);
    }

    public List<TipoAlerta> todasLasAlertas() {
        return alertas.findAllByOrderByPrioridadAscCodigoAsc();
    }

    public List<TipoDano> danosActivos() {
        return danos.findByEstadoOrderByNombreAsc(EstadoMaestro.ACTIVO);
    }

    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public CatalogoMaestro guardar(String tipo, Long id, CatalogoForm form) {
        normalizar(tipo, form);
        validacion.comprobar(form);
        CatalogoMaestro item = id == null ? nuevo(tipo) : obtener(tipo, id);
        EstadoMaestro estado = Validacion.valor(EstadoMaestro.class, form.getEstado(), "estado");
        Optional<? extends CatalogoMaestro> repetido = buscarCodigo(tipo, form.getCodigo());
        if (repetido.isPresent() && !Objects.equals(repetido.get().getId(), id)) {
            throw new ReglaNegocioException("codigo", "Este código ya está registrado. Usa otro.");
        }
        // Se comprueban las relaciones antes de cambiar el estado de un maestro.
        if (id != null && item.isActivo() && estado == EstadoMaestro.INACTIVO) {
            protegerRelaciones(tipo, id);
        }
        if (item instanceof Ubigeo u) {
            validarUbigeo(u, id, form);
        }
        item.setCodigo(form.getCodigo());
        item.setNombre(form.getNombre());
        item.setEstado(estado);
        if (item instanceof TipoAlerta a) {
            a.setColor(Validacion.valor(ColorAlerta.class, form.getColor(), "color"));
            if (form.getPrioridad() == null || form.getPrioridad() < 1) {
                throw new ReglaNegocioException("prioridad", "La prioridad debe ser un entero mayor que cero.");
            }
            a.setPrioridad(form.getPrioridad());
            a.setDescripcion(form.getDescripcion());
        }
        if (item instanceof TipoDano d) {
            d.setSector(Validacion.valor(SectorDano.class, form.getSector(), "sector"));
            d.setDescripcion(form.getDescripcion());
        }
        CatalogoMaestro guardado = persistir(item);
        bitacora.registrar(id == null ? AccionBitacora.ALTA : AccionBitacora.EDICION, entidad(tipo), guardado.getCodigo(),
                guardado.getNombre() + " · " + guardado.getEstado());
        return guardado;
    }

    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public CatalogoMaestro cambiarEstado(String tipo, Long id) {
        CatalogoMaestro item = obtener(tipo, id);
        if (item.isActivo()) {
            protegerRelaciones(tipo, id);
        }
        item.setEstado(item.isActivo() ? EstadoMaestro.INACTIVO : EstadoMaestro.ACTIVO);
        CatalogoMaestro guardado = persistir(item);
        bitacora.registrar(AccionBitacora.CAMBIO_ESTADO, entidad(tipo), guardado.getCodigo(),
                guardado.getNombre() + " pasa a " + guardado.getEstado());
        return guardado;
    }

    public CatalogoForm formulario(CatalogoMaestro item) {
        CatalogoForm f = new CatalogoForm();
        f.setCodigo(item.getCodigo());
        f.setNombre(item.getNombre());
        f.setEstado(item.getEstado().name());
        if (item instanceof Ubigeo u) {
            f.setDepartamento(u.getDepartamento());
            f.setProvincia(u.getProvincia());
            f.setCapital(u.getCapital());
            f.setRegionNatural(u.getRegionNatural().name());
        }
        if (item instanceof TipoAlerta a) {
            f.setColor(a.getColor().name());
            f.setPrioridad(a.getPrioridad());
            f.setDescripcion(a.getDescripcion());
        }
        if (item instanceof TipoDano d) {
            f.setSector(d.getSector().name());
            f.setDescripcion(d.getDescripcion());
        }
        return f;
    }

    /** Reglas del ubigeo manual: mismo formato y nombres coherentes con el resto del padrón. */
    private void validarUbigeo(Ubigeo u, Long id, CatalogoForm form) {
        if (!form.getCodigo().matches("\\d{6}")) {
            throw new ReglaNegocioException("codigo", "El código de ubigeo tiene 6 dígitos: departamento, provincia y distrito.");
        }
        if (form.getDepartamento().isEmpty()) {
            throw new ReglaNegocioException("departamento", "Ingresa el departamento.");
        }
        if (form.getProvincia().isEmpty()) {
            throw new ReglaNegocioException("provincia", "Ingresa la provincia.");
        }
        RegionNatural region = Validacion.valor(RegionNatural.class, form.getRegionNatural(), "regionNatural");
        String dep = form.getCodigo().substring(0, 2);
        String prov = form.getCodigo().substring(0, 4);
        for (Ubigeo otro : ubigeos.findByCodigoStartingWithAndEstadoOrderByNombreAsc(dep, EstadoMaestro.ACTIVO)) {
            if (Objects.equals(otro.getId(), id)) {
                continue;
            }
            if (!otro.getDepartamento().equals(form.getDepartamento())) {
                throw new ReglaNegocioException("departamento", "El código " + dep + " corresponde a " + otro.getDepartamento() + ".");
            }
            if (otro.getCodigo().startsWith(prov) && !otro.getProvincia().equals(form.getProvincia())) {
                throw new ReglaNegocioException("provincia", "El código " + prov + " corresponde a la provincia " + otro.getProvincia() + ".");
            }
        }
        u.setDepartamento(form.getDepartamento());
        u.setProvincia(form.getProvincia());
        u.setCapital(form.getCapital().isEmpty() ? null : form.getCapital());
        u.setRegionNatural(region);
    }

    private void protegerRelaciones(String tipo, Long id) {
        if ("ubigeos".equals(tipo) && estaciones.existsByUbigeoIdAndEstado(id, EstadoMaestro.ACTIVO)) {
            throw new ReglaNegocioException("estado", "No se puede desactivar un distrito con estaciones activas.");
        }
        boolean asociado = switch (tipo) {
            case "ubigeos" -> sismos.existsByUbigeoIdAndActivoTrue(id);
            case "alertas" -> sismos.existsByTipoAlertaIdAndActivoTrue(id);
            case "danos" -> reportes.existsByTipoDanoId(id);
            default -> throw desconocido();
        };
        if (asociado) {
            throw new ReglaNegocioException("estado", "No se puede desactivar: este registro tiene reportes asociados. "
                    + "Conserva su estado para mantener la trazabilidad.");
        }
    }

    Optional<? extends CatalogoMaestro> buscarCodigo(String tipo, String codigo) {
        return switch (tipo) {
            case "ubigeos" -> ubigeos.findByCodigo(codigo);
            case "alertas" -> alertas.findByCodigo(codigo);
            case "danos" -> danos.findByCodigo(codigo);
            default -> throw desconocido();
        };
    }

    CatalogoMaestro persistir(CatalogoMaestro item) {
        if (item instanceof Ubigeo u) {
            return ubigeos.saveAndFlush(u);
        }
        if (item instanceof TipoAlerta a) {
            return alertas.saveAndFlush(a);
        }
        if (item instanceof TipoDano d) {
            return danos.saveAndFlush(d);
        }
        throw desconocido();
    }

    private CatalogoMaestro nuevo(String tipo) {
        return switch (tipo) {
            case "ubigeos" -> new Ubigeo();
            case "alertas" -> new TipoAlerta();
            case "danos" -> new TipoDano();
            default -> throw desconocido();
        };
    }

    private void normalizar(String tipo, CatalogoForm f) {
        f.setCodigo(Validacion.codigo(f.getCodigo()));
        f.setDescripcion(Validacion.limpiar(f.getDescripcion()));
        if ("ubigeos".equals(tipo)) {
            f.setNombre(Validacion.nombreOficial(f.getNombre()));
            f.setDepartamento(Validacion.nombreOficial(f.getDepartamento()));
            f.setProvincia(Validacion.nombreOficial(f.getProvincia()));
            f.setCapital(Validacion.nombreOficial(f.getCapital()));
        } else {
            f.setNombre(Validacion.limpiar(f.getNombre()));
        }
    }

    private static String entidad(String tipo) {
        return switch (tipo) {
            case "ubigeos" -> "UBIGEO";
            case "alertas" -> "TIPO_ALERTA";
            default -> "TIPO_DANO";
        };
    }

    private NoEncontradoException falta() {
        return new NoEncontradoException("No encontramos el registro del catálogo.");
    }

    private NoEncontradoException desconocido() {
        return new NoEncontradoException("El catálogo solicitado no existe.");
    }
}
