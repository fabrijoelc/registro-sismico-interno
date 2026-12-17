package pe.isil.sismos.service;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.isil.sismos.dto.FiltroSismos;
import pe.isil.sismos.dto.SeguimientoForm;
import pe.isil.sismos.dto.SismoForm;
import pe.isil.sismos.model.*;
import pe.isil.sismos.repository.*;

@Service
@Transactional(readOnly = true)
public class SismoService {
    static final ZoneId LIMA = ZoneId.of("America/Lima");

    /** Columnas permitidas para ordenar. Evita ordenar por propiedades arbitrarias enviadas en la URL. */
    private static final Map<String, String> ORDEN = Map.of(
            "fecha", "fechaHora", "magnitud", "magnitud", "profundidad", "profundidadKm", "codigo", "codigo",
            "departamento", "ubigeo.departamento", "estado", "estado", "alerta", "tipoAlerta.prioridad",
            "registro", "fechaRegistro");

    private final SismoRepository sismos;
    private final UbigeoRepository ubigeos;
    private final TipoAlertaRepository alertas;
    private final ReporteDanoRepository danos;
    private final Validacion validacion;
    private final BitacoraService bitacora;
    private final EstacionRepository estaciones;
    private final SeguimientoSismoRepository seguimiento;

    public SismoService(SismoRepository s, UbigeoRepository u, TipoAlertaRepository a, ReporteDanoRepository d,
                        Validacion v, BitacoraService b, EstacionRepository estaciones,
                        SeguimientoSismoRepository seguimiento) {
        sismos = s;
        ubigeos = u;
        alertas = a;
        danos = d;
        validacion = v;
        bitacora = b;
        this.estaciones = estaciones;
        this.seguimiento = seguimiento;
    }

    /** Normaliza los parámetros y devuelve un aviso si el rango de fechas no es válido. */
    public String normalizar(FiltroSismos f) {
        String aviso = null;
        f.setQ(Validacion.limpiar(f.getQ()));
        if (f.getQ().length() > 60) {
            f.setQ(f.getQ().substring(0, 60));
        }
        String estado = Validacion.limpiar(f.getEstado());
        if (!estado.equals(FiltroSismos.POR_REVISAR)) {
            try {
                estado = estado.isEmpty() ? "" : EstadoSismo.valueOf(estado).name();
            } catch (IllegalArgumentException e) {
                estado = "";
            }
        }
        f.setEstado(estado);
        f.setDep(Validacion.limpiar(f.getDep()).matches("\\d{2}") ? f.getDep().trim() : "");
        if (f.getDesde() != null && f.getHasta() != null && f.getDesde().isAfter(f.getHasta())) {
            aviso = "La fecha inicial no puede ser posterior a la fecha final. Se muestran los reportes sin filtro de fechas.";
            f.setDesde(null);
            f.setHasta(null);
        }
        f.setOrden(ORDEN.containsKey(f.getOrden()) ? f.getOrden() : "fecha");
        f.setDir("asc".equals(f.getDir()) ? "asc" : "desc");
        f.setPage(Math.max(0, f.getPage()));
        f.setSize(Validacion.tamanoPagina(f.getSize()));
        return aviso;
    }

    public Page<Sismo> buscar(FiltroSismos f) {
        normalizar(f);
        return buscarPagina(f, true);
    }

    /** Exportación con los mismos filtros y orden del listado, sin paginar. */
    public List<Sismo> exportar(FiltroSismos f) {
        normalizar(f);
        return sismos.findAll(especificacion(f, true), orden(f));
    }

    @PreAuthorize("hasRole('ADMIN')")
    public Page<Sismo> archivo(FiltroSismos f) {
        normalizar(f);
        return buscarPagina(f, false);
    }

    private Page<Sismo> buscarPagina(FiltroSismos f, boolean activos) {
        Page<Sismo> pagina = sismos.findAll(especificacion(f, activos), PageRequest.of(f.getPage(), f.getSize(), orden(f)));
        if (f.getPage() > Math.max(0, pagina.getTotalPages() - 1)) {
            f.setPage(Math.max(0, pagina.getTotalPages() - 1));
            pagina = sismos.findAll(especificacion(f, activos), PageRequest.of(f.getPage(), f.getSize(), orden(f)));
        }
        return pagina;
    }

    public Sismo obtener(Long id) {
        return sismos.findByIdAndActivoTrue(id)
                .orElseThrow(() -> new NoEncontradoException("El reporte sísmico no existe o fue dado de baja."));
    }

    public List<SeguimientoSismo> historial(Long id) {
        return seguimiento.findBySismoIdOrderByFechaDescIdDesc(id);
    }

    @PreAuthorize("hasAnyRole('ADMIN','OPERADOR')")
    @Transactional
    public void agregarSeguimiento(Long id, SeguimientoForm form) {
        form.setNota(Validacion.limpiar(form.getNota()));
        validacion.comprobar(form);
        Sismo sismo = obtenerParaActualizar(id);
        EstadoSismo anterior = sismo.getEstado();
        sismo.setEstado(form.getEstado());
        anotar(sismo, anterior, form.getNota());
        bitacora.registrar(AccionBitacora.CAMBIO_ESTADO, "SEGUIMIENTO", sismo.getCodigo(),
                anterior + " → " + sismo.getEstado());
    }

    @PreAuthorize("hasRole('ADMIN')")
    public Sismo obtenerArchivado(Long id) {
        return sismos.findByIdAndActivoFalse(id)
                .orElseThrow(() -> new NoEncontradoException("El reporte no está en el archivo de bajas."));
    }

    public Optional<Sismo> buscarPorCodigo(String codigo) {
        return sismos.findByCodigo(Validacion.codigo(codigo));
    }

    @PreAuthorize("hasAnyRole('ADMIN','OPERADOR')")
    @Transactional
    public Sismo guardar(Long id, SismoForm form) {
        boolean nuevo = id == null;
        Sismo s = aplicar(id, form);
        bitacora.registrar(nuevo ? AccionBitacora.ALTA : AccionBitacora.EDICION, "SISMO", s.getCodigo(),
                "M " + s.getMagnitud() + " · " + s.getUbigeo().getUbicacion() + " · " + s.getTipoAlerta().getNombre()
                        + " · " + s.getEstado());
        return s;
    }

    /** Alta desde una carga masiva: aplica las mismas reglas; la carga se registra una sola vez en la bitácora. */
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public Sismo crearImportado(SismoForm form) {
        return aplicar(null, form);
    }

    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public void darBaja(Long id) {
        Sismo s = obtenerParaActualizar(id);
        if (danos.existsBySismoId(id)) {
            throw new ReglaNegocioException("Este sismo tiene reportes de daño asociados y debe conservarse disponible para consulta.");
        }
        s.setActivo(false);
        sismos.saveAndFlush(s);
        bitacora.registrar(AccionBitacora.BAJA, "SISMO", s.getCodigo(), "Baja lógica; estado conservado: " + s.getEstado());
    }

    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public Sismo restaurar(Long id) {
        Sismo s = obtenerArchivado(id);
        if (!s.getUbigeo().isActivo() || !s.getTipoAlerta().isActivo()) {
            throw new ReglaNegocioException("No se puede restaurar: el ubigeo o tipo de alerta asociado está inactivo. Activa primero sus catálogos.");
        }
        s.setActivo(true);
        Sismo guardado = sismos.saveAndFlush(s);
        bitacora.registrar(AccionBitacora.RESTAURACION, "SISMO", s.getCodigo(), "Vuelve al listado activo con estado " + s.getEstado());
        return guardado;
    }

    public SismoForm formulario(Sismo s) {
        SismoForm f = new SismoForm();
        f.setCodigo(s.getCodigo());
        f.setFechaHora(s.getFechaHora());
        f.setMagnitud(s.getMagnitud());
        f.setProfundidadKm(s.getProfundidadKm());
        f.setReferencia(s.getReferencia());
        f.setUbigeoId(s.getUbigeo().getId());
        f.setDepartamento(s.getUbigeo().getCodigoDepartamento());
        f.setProvincia(s.getUbigeo().getCodigoProvincia());
        f.setTipoAlertaId(s.getTipoAlerta().getId());
        f.setEstacionId(s.getEstacion() == null ? null : s.getEstacion().getId());
        f.setCanal(s.getCanal().name());
        f.setEstado(s.getEstado().name());
        f.setLatitud(s.getLatitud());
        f.setLongitud(s.getLongitud());
        f.setObservaciones(s.getObservaciones());
        return f;
    }

    /** Reglas de negocio del registro y la edición. Se ejecutan aunque la solicitud no provenga del formulario. */
    private Sismo aplicar(Long id, SismoForm form) {
        form.setCodigo(Validacion.codigo(form.getCodigo()));
        form.setReferencia(Validacion.limpiar(form.getReferencia()));
        form.setObservaciones(Validacion.limpiar(form.getObservaciones()));
        validacion.comprobar(form);
        LocalDateTime ahora = LocalDateTime.now(LIMA);
        if (form.getFechaHora().isBefore(LocalDateTime.of(1900, 1, 1, 0, 0))) {
            throw new ReglaNegocioException("fechaHora", "La fecha y hora no pueden ser anteriores al año 1900.");
        }
        if (form.getFechaHora().isAfter(ahora)) {
            throw new ReglaNegocioException("fechaHora", "La fecha y hora no pueden estar en el futuro.");
        }
        if ((form.getLatitud() == null) != (form.getLongitud() == null)) {
            throw new ReglaNegocioException("longitud", "Ingresa latitud y longitud juntas, o deja ambas vacías.");
        }
        Optional<Sismo> repetido = sismos.findByCodigo(form.getCodigo());
        if (repetido.isPresent() && !Objects.equals(repetido.get().getId(), id)) {
            throw new ReglaNegocioException("codigo", "Este código ya está registrado, incluso si el reporte fue dado de baja.");
        }
        Ubigeo ubigeo = ubigeos.findById(form.getUbigeoId()).filter(CatalogoMaestro::isActivo)
                .orElseThrow(() -> new ReglaNegocioException("ubigeoId", "Selecciona un distrito (ubigeo) activo del catálogo."));
        TipoAlerta alerta = alertas.findById(form.getTipoAlertaId()).filter(CatalogoMaestro::isActivo)
                .orElseThrow(() -> new ReglaNegocioException("tipoAlertaId", "Selecciona un tipo de alerta activo del catálogo."));
        Sismo s = id == null ? new Sismo() : obtenerParaActualizar(id);
        EstadoSismo anterior = id == null ? null : s.getEstado();
        Estacion estacion = resolverEstacion(form.getEstacionId(), s.getEstacion());
        if (id == null) {
            s.setFechaRegistro(ahora);
            s.setRegistradoPor(UsuarioActual.nombre());
        }
        s.setCodigo(form.getCodigo());
        s.setFechaHora(form.getFechaHora());
        s.setMagnitud(form.getMagnitud());
        s.setProfundidadKm(form.getProfundidadKm());
        s.setReferencia(form.getReferencia());
        s.setUbigeo(ubigeo);
        s.setTipoAlerta(alerta);
        s.setEstacion(estacion);
        s.setCanal(Validacion.valor(CanalRecepcion.class, form.getCanal(), "canal"));
        s.setEstado(Validacion.valor(EstadoSismo.class, form.getEstado(), "estado"));
        s.setLatitud(form.getLatitud());
        s.setLongitud(form.getLongitud());
        s.setObservaciones(form.getObservaciones().isEmpty() ? null : form.getObservaciones());
        Sismo guardado = sismos.saveAndFlush(s);
        if (anterior != guardado.getEstado()) {
            anotar(guardado, anterior, anterior == null ? "Evento registrado." : "Estado actualizado al editar el reporte.");
        }
        return guardado;
    }

    private Sismo obtenerParaActualizar(Long id) {
        return sismos.buscarActivoParaActualizar(id)
                .orElseThrow(() -> new NoEncontradoException("El reporte sísmico no existe o fue dado de baja."));
    }

    private Estacion resolverEstacion(Long id, Estacion actual) {
        if (id == null) {
            return null;
        }
        if (actual != null && Objects.equals(actual.getId(), id)) {
            return actual;
        }
        return estaciones.findById(id).filter(Estacion::isActivo)
                .orElseThrow(() -> new ReglaNegocioException("estacionId", "Selecciona una estación activa."));
    }

    private void anotar(Sismo sismo, EstadoSismo anterior, String nota) {
        seguimiento.save(new SeguimientoSismo(sismo, anterior, nota, UsuarioActual.nombre(), LocalDateTime.now(LIMA)));
    }

    private static Sort orden(FiltroSismos f) {
        Sort.Direction dir = "asc".equals(f.getDir()) ? Sort.Direction.ASC : Sort.Direction.DESC;
        return Sort.by(dir, ORDEN.get(f.getOrden())).and(Sort.by(Sort.Direction.DESC, "id"));
    }

    static Specification<Sismo> especificacion(FiltroSismos f, boolean activos) {
        return (root, query, cb) -> {
            List<Predicate> p = new ArrayList<>();
            p.add(activos ? cb.isTrue(root.get("activo")) : cb.isFalse(root.get("activo")));
            if (!f.getQ().isEmpty()) {
                String patron = "%" + f.getQ().toLowerCase(Locale.ROOT) + "%";
                p.add(cb.or(cb.like(cb.lower(root.get("codigo")), patron), cb.like(cb.lower(root.get("referencia")), patron)));
            }
            if (FiltroSismos.POR_REVISAR.equals(f.getEstado())) {
                p.add(root.get("estado").in(EstadoSismo.PENDIENTE, EstadoSismo.EN_VERIFICACION));
            } else if (!f.getEstado().isEmpty()) {
                p.add(cb.equal(root.get("estado"), EstadoSismo.valueOf(f.getEstado())));
            }
            if (!f.getDep().isEmpty()) {
                Join<Sismo, Ubigeo> u = root.join("ubigeo");
                p.add(cb.like(u.get("codigo"), f.getDep() + "%"));
            }
            if (f.getAlerta() != null) {
                p.add(cb.equal(root.get("tipoAlerta").get("id"), f.getAlerta()));
            }
            if (f.getDesde() != null) {
                p.add(cb.greaterThanOrEqualTo(root.get("fechaHora"), f.getDesde().atStartOfDay()));
            }
            if (f.getHasta() != null) {
                p.add(cb.lessThan(root.get("fechaHora"), f.getHasta().plusDays(1).atStartOfDay()));
            }
            return cb.and(p.toArray(new Predicate[0]));
        };
    }
}
