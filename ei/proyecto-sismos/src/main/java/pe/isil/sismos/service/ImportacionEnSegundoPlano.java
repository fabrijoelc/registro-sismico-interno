package pe.isil.sismos.service;

import jakarta.annotation.PreDestroy;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import pe.isil.sismos.dto.ResultadoImportacion;
import pe.isil.sismos.model.TipoImportacion;
import pe.isil.sismos.model.Usuario;
import pe.isil.sismos.repository.UsuarioRepository;

/** Ejecuta fuera de la petición HTTP la misma importación transaccional del flujo directo. */
@Service
@PreAuthorize("hasRole('ADMIN')")
public class ImportacionEnSegundoPlano {
    private static final Logger LOG = LoggerFactory.getLogger(ImportacionEnSegundoPlano.class);
    private static final int LIMITE_HISTORIAL = 32;
    private static final int HORAS_RETENCION = 2;
    private static final int SEGUNDOS_REENVIO = 30;
    // Un solo consumidor serializa las cargas en cola, mientras los hilos HTTP atienden al usuario.
    private final ThreadPoolExecutor ejecutor = new ThreadPoolExecutor(1, 1, 0, TimeUnit.SECONDS,
            new ArrayBlockingQueue<>(4), Thread.ofPlatform().name("sismos-csv-", 1).factory());
    private final Map<UUID, Trabajo> trabajos = new LinkedHashMap<>();
    private final Map<UUID, String> huellas = new HashMap<>();
    private final ImportacionService importaciones;
    private final UsuarioRepository usuarios;

    public ImportacionEnSegundoPlano(ImportacionService importaciones, UsuarioRepository usuarios) {
        this.importaciones = importaciones;
        this.usuarios = usuarios;
    }

    public enum Estado {
        EN_COLA("En cola"), PROCESANDO("Procesando"), COMPLETADO("Completado"),
        RECHAZADO("Rechazado"), FALLIDO("Fallido");

        private final String etiqueta;

        Estado(String etiqueta) { this.etiqueta = etiqueta; }

        public String getEtiqueta() { return etiqueta; }
    }

    public record Trabajo(UUID id, TipoImportacion tipo, String archivo, String propietario,
                          LocalDateTime solicitado, LocalDateTime actualizado, Estado estado,
                          String hilo, ResultadoImportacion resultado, List<String> observaciones, Avance avance) {
        public boolean enCurso() { return estado == Estado.EN_COLA || estado == Estado.PROCESANDO; }

        public int getProcesadas() { return avance.procesadas(); }

        public int getTotalFilas() { return avance.total(); }

        public int getPorcentaje() { return estado == Estado.COMPLETADO ? 100 : avance.porcentaje(); }

        public long getSegundos() { return avance.segundos(); }
    }

    /**
     * Avance compartido entre el hilo que importa (escribe) y los hilos HTTP que consultan (leen).
     * Los campos volatile garantizan que cada consulta vea el último valor publicado sin bloquear la carga.
     */
    public static final class Avance implements ProgresoImportacion {
        private volatile int procesadas;
        private volatile int total;
        private volatile long inicio;
        private volatile long fin;

        @Override
        public void avanzar(int procesadas, int total) {
            this.total = total;
            this.procesadas = Math.min(procesadas, total);
        }

        void iniciar() { inicio = System.nanoTime(); }

        void terminar() {
            fin = System.nanoTime();
            procesadas = total;
        }

        public int procesadas() { return procesadas; }

        public int total() { return total; }

        public int porcentaje() { return total == 0 ? 0 : (int) Math.min(99, Math.round(procesadas * 100.0 / total)); }

        public long segundos() {
            if (inicio == 0) {
                return 0;
            }
            long hasta = fin == 0 ? System.nanoTime() : fin;
            return TimeUnit.NANOSECONDS.toSeconds(hasta - inicio);
        }
    }

    /** Los bytes pertenecen a la tarea desde antes de retornar al navegador. */
    public synchronized UUID iniciar(String tipoTexto, String archivo, byte[] bytes) {
        TipoImportacion tipo = ImportacionService.tipo(tipoTexto);
        if (bytes == null || bytes.length == 0) {
            throw new ImportacionException(List.of("Selecciona un archivo CSV con datos."));
        }
        if (bytes.length > ImportacionService.MAX_BYTES) {
            throw new ImportacionException(List.of("El archivo supera el máximo de 5 MB."));
        }

        eliminarExpirados();
        String huella = huella(tipo, UsuarioActual.nombre(), bytes);
        UUID repetido = mismoEnvio(huella);
        if (repetido != null) {
            return repetido;
        }
        if (trabajos.size() >= LIMITE_HISTORIAL) {
            trabajos.values().stream().filter(t -> !t.enCurso()).findFirst()
                    .ifPresent(t -> trabajos.remove(t.id()));
        }
        UUID id = UUID.randomUUID();
        LocalDateTime ahora = LocalDateTime.now(SismoService.LIMA);
        Trabajo trabajo = new Trabajo(id, tipo, ImportacionService.nombreArchivo(archivo), UsuarioActual.nombre(),
                ahora, ahora, Estado.EN_COLA, null, null, List.of(), new Avance());
        trabajos.put(id, trabajo);
        huellas.keySet().retainAll(trabajos.keySet());
        huellas.put(id, huella);
        try {
            ejecutor.execute(() -> procesar(trabajo, bytes));
        } catch (RejectedExecutionException e) {
            trabajos.remove(id);
            huellas.remove(id);
            throw new ReglaNegocioException("La cola de importación está llena. Espera a que termine una carga y vuelve a intentarlo.");
        }
        return id;
    }

    public synchronized Trabajo consultar(UUID id) {
        eliminarExpirados();
        Trabajo trabajo = trabajos.get(id);
        if (trabajo == null || !trabajo.propietario().equals(UsuarioActual.nombre())) {
            throw new NoEncontradoException("Esta carga ya no está disponible. Consulta el historial en Importar datos.");
        }
        return trabajo;
    }

    public synchronized List<Trabajo> recientes() {
        eliminarExpirados();
        String propietario = UsuarioActual.nombre();
        return new ArrayList<>(trabajos.values()).reversed().stream()
                .filter(t -> t.propietario().equals(propietario)).limit(12).toList();
    }

    private void procesar(Trabajo trabajo, byte[] bytes) {
        String hilo = Thread.currentThread().getName();
        trabajo.avance().iniciar();
        actualizar(trabajo, Estado.PROCESANDO, hilo, null, List.of());
        try {
            Usuario usuario = usuarios.findByUsernameIgnoreCase(trabajo.propietario())
                    .filter(u -> u.isActivo() && u.isAdministrador()).orElse(null);
            if (usuario == null) {
                actualizar(trabajo, Estado.RECHAZADO, hilo, null,
                        List.of("La cuenta ya no tiene permiso para importar datos."));
                return;
            }
            var contexto = SecurityContextHolder.createEmptyContext();
            contexto.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(usuario.getUsername(), null,
                    List.of(new SimpleGrantedAuthority("ROLE_" + usuario.getRol().name()))));
            SecurityContextHolder.setContext(contexto);
            ResultadoImportacion resultado = importaciones.importar(trabajo.tipo().name(), trabajo.archivo(), bytes,
                    trabajo.avance());
            trabajo.avance().terminar();
            actualizar(trabajo, Estado.COMPLETADO, hilo, resultado, List.of());
        } catch (ImportacionException e) {
            actualizar(trabajo, Estado.RECHAZADO, hilo, null, e.getErrores());
        } catch (DataIntegrityViolationException e) {
            actualizar(trabajo, Estado.RECHAZADO, hilo, null,
                    List.of("La base rechazó un dato duplicado o una referencia inválida. No se guardaron filas."));
        } catch (RuntimeException e) {
            LOG.warn("La importación en segundo plano {} falló ({})", trabajo.id(), e.getClass().getSimpleName());
            actualizar(trabajo, Estado.FALLIDO, hilo, null,
                    List.of("No se pudo completar la importación. Consulta el historial antes de volver a intentarlo."));
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    private synchronized void actualizar(Trabajo trabajo, Estado estado, String hilo,
                                        ResultadoImportacion resultado, List<String> observaciones) {
        trabajos.put(trabajo.id(), new Trabajo(trabajo.id(), trabajo.tipo(), trabajo.archivo(), trabajo.propietario(),
                trabajo.solicitado(), LocalDateTime.now(SismoService.LIMA), estado, hilo,
                resultado, List.copyOf(observaciones), trabajo.avance()));
    }

    private void eliminarExpirados() {
        LocalDateTime limite = LocalDateTime.now(SismoService.LIMA).minusHours(HORAS_RETENCION);
        trabajos.values().removeIf(t -> !t.enCurso() && t.actualizado().isBefore(limite));
        huellas.keySet().retainAll(trabajos.keySet());
    }

    /**
     * Un doble clic o un reenvío inmediato del mismo archivo devuelve la carga ya solicitada: así no se encola
     * una segunda copia que terminaría rechazada por duplicados.
     */
    private UUID mismoEnvio(String huella) {
        LocalDateTime reciente = LocalDateTime.now(SismoService.LIMA).minusSeconds(SEGUNDOS_REENVIO);
        return huellas.entrySet().stream()
                .filter(e -> e.getValue().equals(huella))
                .map(e -> trabajos.get(e.getKey()))
                .filter(t -> t != null && (t.enCurso()
                        || t.estado() == Estado.COMPLETADO && t.actualizado().isAfter(reciente)))
                .map(Trabajo::id).findFirst().orElse(null);
    }

    private static String huella(TipoImportacion tipo, String propietario, byte[] bytes) {
        try {
            byte[] resumen = MessageDigest.getInstance("SHA-256").digest(bytes);
            return tipo.name() + '|' + propietario + '|' + HexFormat.of().formatHex(resumen);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 no disponible", e);
        }
    }

    @PreDestroy
    void detener() {
        ejecutor.shutdown();
        try {
            if (!ejecutor.awaitTermination(10, TimeUnit.SECONDS)) {
                ejecutor.shutdownNow();
            }
        } catch (InterruptedException e) {
            ejecutor.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }
}
