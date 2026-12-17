package pe.isil.sismos.service;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import pe.isil.sismos.dto.FiltroBitacora;
import pe.isil.sismos.model.AccionBitacora;
import pe.isil.sismos.model.Bitacora;
import pe.isil.sismos.repository.BitacoraRepository;

@Service
public class BitacoraService {
    private static final ZoneId LIMA = ZoneId.of("America/Lima");
    private final BitacoraRepository repositorio;

    public BitacoraService(BitacoraRepository repositorio) {
        this.repositorio = repositorio;
    }

    /** Se une a la transacción de la operación: si la operación se revierte, el registro también. */
    @Transactional
    public void registrar(AccionBitacora accion, String entidad, String referencia, String detalle) {
        guardar(UsuarioActual.nombre(), accion, entidad, referencia, detalle);
    }

    /** Transacción independiente para intentos fallidos o rechazados que deben quedar registrados. */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void registrarAparte(String usuario, AccionBitacora accion, String entidad, String referencia, String detalle) {
        guardar(usuario, accion, entidad, referencia, detalle);
    }

    @PreAuthorize("hasRole('ADMIN')")
    @Transactional(readOnly = true)
    public Page<Bitacora> buscar(FiltroBitacora f) {
        normalizar(f);
        Specification<Bitacora> spec = (root, query, cb) -> {
            List<Predicate> p = new ArrayList<>();
            if (!f.getUsuario().isEmpty()) {
                p.add(cb.equal(root.get("usuario"), f.getUsuario()));
            }
            if (!f.getAccion().isEmpty()) {
                p.add(cb.equal(root.get("accion"), AccionBitacora.valueOf(f.getAccion())));
            }
            if (!f.getQ().isEmpty()) {
                String patron = "%" + f.getQ().toLowerCase(Locale.ROOT) + "%";
                p.add(cb.or(cb.like(cb.lower(root.get("referencia")), patron), cb.like(cb.lower(root.get("detalle")), patron),
                        cb.like(cb.lower(root.get("entidad")), patron)));
            }
            return cb.and(p.toArray(new Predicate[0]));
        };
        Sort.Direction dir = "asc".equals(f.getDir()) ? Sort.Direction.ASC : Sort.Direction.DESC;
        Sort orden = Sort.by(dir, "fecha").and(Sort.by(dir, "id"));
        Page<Bitacora> pagina = repositorio.findAll(spec, PageRequest.of(f.getPage(), f.getSize(), orden));
        if (f.getPage() > Math.max(0, pagina.getTotalPages() - 1)) {
            f.setPage(Math.max(0, pagina.getTotalPages() - 1));
            pagina = repositorio.findAll(spec, PageRequest.of(f.getPage(), f.getSize(), orden));
        }
        return pagina;
    }

    @Transactional(readOnly = true)
    public List<String> usuarios() {
        return repositorio.usuarios();
    }

    private void normalizar(FiltroBitacora f) {
        f.setUsuario(Validacion.limpiar(f.getUsuario()));
        f.setQ(Validacion.limpiar(f.getQ()));
        String accion = Validacion.limpiar(f.getAccion());
        try {
            f.setAccion(accion.isEmpty() ? "" : AccionBitacora.valueOf(accion).name());
        } catch (IllegalArgumentException e) {
            f.setAccion("");
        }
        f.setDir("asc".equals(f.getDir()) ? "asc" : "desc");
        f.setPage(Math.max(0, f.getPage()));
        f.setSize(Validacion.tamanoPagina(f.getSize()));
    }

    private void guardar(String usuario, AccionBitacora accion, String entidad, String referencia, String detalle) {
        Bitacora b = new Bitacora();
        b.setFecha(LocalDateTime.now(LIMA));
        b.setUsuario(recortar(usuario == null || usuario.isBlank() ? "anónimo" : usuario, 50));
        b.setAccion(accion);
        b.setEntidad(recortar(entidad, 30));
        b.setReferencia(referencia == null ? null : recortar(referencia, 60));
        b.setDetalle(detalle == null ? null : recortar(detalle, 500));
        repositorio.save(b);
    }

    private static String recortar(String texto, int max) {
        return texto.length() <= max ? texto : texto.substring(0, max - 1) + "…";
    }
}
