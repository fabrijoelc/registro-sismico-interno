package pe.isil.sismos.service;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.isil.sismos.dto.FiltroUbigeos;
import pe.isil.sismos.dto.Opcion;
import pe.isil.sismos.dto.ResumenUbigeos;
import pe.isil.sismos.model.*;
import pe.isil.sismos.repository.ImportacionRepository;
import pe.isil.sismos.repository.UbigeoRepository;

/** Consulta paginada del padrón de 1891 distritos y opciones en cascada para los formularios. */
@Service
@Transactional(readOnly = true)
public class UbigeoService {
    private static final Map<String, String> ORDEN = Map.of(
            "codigo", "codigo", "distrito", "nombre", "provincia", "provincia",
            "departamento", "departamento", "region", "regionNatural", "estado", "estado");

    private final UbigeoRepository ubigeos;
    private final ImportacionRepository importaciones;

    public UbigeoService(UbigeoRepository ubigeos, ImportacionRepository importaciones) {
        this.ubigeos = ubigeos;
        this.importaciones = importaciones;
    }

    public Page<Ubigeo> buscar(FiltroUbigeos f) {
        normalizar(f);
        Specification<Ubigeo> spec = (root, query, cb) -> {
            List<Predicate> p = new ArrayList<>();
            if (!f.getQ().isEmpty()) {
                String patron = "%" + f.getQ().toLowerCase(Locale.ROOT) + "%";
                p.add(cb.or(cb.like(root.get("codigo"), f.getQ() + "%"),
                        cb.like(cb.lower(root.get("nombre")), patron),
                        cb.like(cb.lower(root.get("provincia")), patron),
                        cb.like(cb.lower(root.get("departamento")), patron),
                        cb.like(cb.lower(root.get("capital")), patron)));
            }
            if (!f.getProv().isEmpty()) {
                p.add(cb.like(root.get("codigo"), f.getProv() + "%"));
            } else if (!f.getDep().isEmpty()) {
                p.add(cb.like(root.get("codigo"), f.getDep() + "%"));
            }
            if (!f.getRegion().isEmpty()) {
                p.add(cb.equal(root.get("regionNatural"), RegionNatural.valueOf(f.getRegion())));
            }
            if (!f.getEstado().isEmpty()) {
                p.add(cb.equal(root.get("estado"), EstadoMaestro.valueOf(f.getEstado())));
            }
            return cb.and(p.toArray(new Predicate[0]));
        };
        Sort.Direction dir = "desc".equals(f.getDir()) ? Sort.Direction.DESC : Sort.Direction.ASC;
        Sort orden = Sort.by(dir, ORDEN.get(f.getOrden())).and(Sort.by(Sort.Direction.ASC, "codigo"));
        Page<Ubigeo> pagina = ubigeos.findAll(spec, PageRequest.of(f.getPage(), f.getSize(), orden));
        if (f.getPage() > Math.max(0, pagina.getTotalPages() - 1)) {
            f.setPage(Math.max(0, pagina.getTotalPages() - 1));
            pagina = ubigeos.findAll(spec, PageRequest.of(f.getPage(), f.getSize(), orden));
        }
        return pagina;
    }

    public List<Opcion> departamentos() {
        return ubigeos.departamentos();
    }

    public List<Opcion> provincias(String dep) {
        return dep == null || !dep.matches("\\d{2}") ? List.of() : ubigeos.provincias(dep);
    }

    public List<Opcion> departamentosActivos() {
        return ubigeos.departamentosActivos();
    }

    public List<Opcion> provinciasActivas(String dep) {
        return dep == null || !dep.matches("\\d{2}") ? List.of() : ubigeos.provinciasActivas(dep);
    }

    public List<Opcion> distritosActivos(String prov) {
        if (prov == null || !prov.matches("\\d{4}")) {
            return List.of();
        }
        return ubigeos.findByCodigoStartingWithAndEstadoOrderByNombreAsc(prov, EstadoMaestro.ACTIVO).stream()
                .map(u -> new Opcion(String.valueOf(u.getId()), u.getNombre() + " · " + u.getCodigo()))
                .toList();
    }

    public ResumenUbigeos resumen() {
        return new ResumenUbigeos(ubigeos.count(), ubigeos.contarProvincias(), ubigeos.contarDepartamentos(),
                ubigeos.countByEstado(EstadoMaestro.ACTIVO), ubigeos.countByEstado(EstadoMaestro.INACTIVO),
                ubigeos.countByNotaIsNotNull(),
                importaciones.findFirstByTipoOrderByFechaDescIdDesc(TipoImportacion.UBIGEO).orElse(null));
    }

    public String nombreDepartamento(String dep) {
        return departamentos().stream().filter(o -> o.valor().equals(dep)).map(Opcion::etiqueta).findFirst().orElse("");
    }

    private void normalizar(FiltroUbigeos f) {
        f.setQ(Validacion.limpiar(f.getQ()));
        if (f.getQ().length() > 60) {
            f.setQ(f.getQ().substring(0, 60));
        }
        f.setDep(Validacion.limpiar(f.getDep()).matches("\\d{2}") ? f.getDep().trim() : "");
        String prov = Validacion.limpiar(f.getProv());
        f.setProv(prov.matches("\\d{4}") && (f.getDep().isEmpty() || prov.startsWith(f.getDep())) ? prov : "");
        f.setRegion(valorEnum(RegionNatural.class, f.getRegion()));
        f.setEstado(valorEnum(EstadoMaestro.class, f.getEstado()));
        f.setOrden(ORDEN.containsKey(f.getOrden()) ? f.getOrden() : "codigo");
        f.setDir("desc".equals(f.getDir()) ? "desc" : "asc");
        f.setPage(Math.max(0, f.getPage()));
        f.setSize(Validacion.tamanoPagina(f.getSize()));
    }

    private static <E extends Enum<E>> String valorEnum(Class<E> tipo, String valor) {
        try {
            String limpio = Validacion.limpiar(valor);
            return limpio.isEmpty() ? "" : Enum.valueOf(tipo, limpio).name();
        } catch (IllegalArgumentException e) {
            return "";
        }
    }
}
