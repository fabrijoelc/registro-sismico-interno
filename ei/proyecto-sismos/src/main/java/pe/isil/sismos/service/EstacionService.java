package pe.isil.sismos.service;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.isil.sismos.dto.EstacionForm;
import pe.isil.sismos.model.AccionBitacora;
import pe.isil.sismos.model.Estacion;
import pe.isil.sismos.model.EstadoMaestro;
import pe.isil.sismos.model.Sismo;
import pe.isil.sismos.model.Ubigeo;
import pe.isil.sismos.repository.EstacionRepository;
import pe.isil.sismos.repository.SismoRepository;
import pe.isil.sismos.repository.UbigeoRepository;

@Service
@Transactional(readOnly = true)
public class EstacionService {
    private final EstacionRepository estaciones;
    private final UbigeoRepository ubigeos;
    private final SismoRepository sismos;
    private final Validacion validacion;
    private final BitacoraService bitacora;

    public EstacionService(EstacionRepository estaciones, UbigeoRepository ubigeos, SismoRepository sismos,
                           Validacion validacion, BitacoraService bitacora) {
        this.estaciones = estaciones;
        this.ubigeos = ubigeos;
        this.sismos = sismos;
        this.validacion = validacion;
        this.bitacora = bitacora;
    }

    public Estacion obtener(Long id) {
        return estaciones.findById(id).orElseThrow(() -> new NoEncontradoException("La estación solicitada no existe."));
    }

    public Page<Estacion> buscar(String texto, int pagina, int tamano, String orden, String direccion) {
        String patron = "%" + Validacion.limpiar(texto).toLowerCase(Locale.ROOT) + "%";
        Sort sort = Sort.by(Sort.Direction.fromString(direccion), orden).and(Sort.by("id"));
        Page<Estacion> resultado = estaciones.buscar(patron, PageRequest.of(pagina, tamano, sort));
        int ultima = Math.max(0, resultado.getTotalPages() - 1);
        return pagina > ultima ? estaciones.buscar(patron, PageRequest.of(ultima, tamano, sort)) : resultado;
    }

    public List<Sismo> eventosRecientes(Long id) {
        return sismos.findByEstacionIdAndActivoTrue(id, PageRequest.of(0, 10,
                Sort.by(Sort.Direction.DESC, "fechaHora", "id"))).getContent();
    }

    public List<Estacion> opciones(Estacion actual) {
        List<Estacion> activas = estaciones.findByEstadoOrderByNombreAscCodigoAsc(EstadoMaestro.ACTIVO);
        if (actual == null || actual.isActivo()) {
            return activas;
        }
        List<Estacion> opciones = new ArrayList<>(activas);
        opciones.add(actual);
        return opciones;
    }

    public EstacionForm formulario(Estacion estacion) {
        EstacionForm form = new EstacionForm();
        form.setCodigo(estacion.getCodigo());
        form.setNombre(estacion.getNombre());
        form.setDepartamento(estacion.getUbigeo().getCodigoDepartamento());
        form.setProvincia(estacion.getUbigeo().getCodigoProvincia());
        form.setUbigeoId(estacion.getUbigeo().getId());
        form.setLatitud(estacion.getLatitud());
        form.setLongitud(estacion.getLongitud());
        return form;
    }

    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public Estacion guardar(Long id, EstacionForm form) {
        form.setCodigo(Validacion.codigo(form.getCodigo()));
        form.setNombre(Validacion.limpiar(form.getNombre()));
        validacion.comprobar(form);
        if (estaciones.findByCodigo(form.getCodigo()).filter(e -> !Objects.equals(e.getId(), id)).isPresent()) {
            throw new ReglaNegocioException("codigo", "Este código de estación ya está registrado.");
        }
        Ubigeo ubicacion = ubigeoActivo(form.getUbigeoId());
        Estacion estacion = id == null ? new Estacion() : obtener(id);
        estacion.setCodigo(form.getCodigo());
        estacion.setNombre(form.getNombre());
        estacion.setUbigeo(ubicacion);
        estacion.setLatitud(form.getLatitud());
        estacion.setLongitud(form.getLongitud());
        Estacion guardada = estaciones.saveAndFlush(estacion);
        bitacora.registrar(id == null ? AccionBitacora.ALTA : AccionBitacora.EDICION, "ESTACION",
                guardada.getCodigo(), guardada.getNombre());
        return guardada;
    }

    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public void cambiarEstado(Long id, EstadoMaestro estado) {
        Estacion estacion = obtener(id);
        if (estacion.getEstado() == estado) {
            return;
        }
        if (estado == EstadoMaestro.ACTIVO) {
            ubigeoActivo(estacion.getUbigeo().getId());
        }
        estacion.setEstado(estado);
        bitacora.registrar(AccionBitacora.CAMBIO_ESTADO, "ESTACION", estacion.getCodigo(), estado.getEtiqueta());
    }

    private Ubigeo ubigeoActivo(Long id) {
        return ubigeos.findById(id).filter(Ubigeo::isActivo)
                .orElseThrow(() -> new ReglaNegocioException("ubigeoId", "Selecciona un distrito activo del padrón."));
    }
}
