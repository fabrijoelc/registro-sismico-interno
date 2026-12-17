package pe.isil.sismos.service;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.isil.sismos.dto.CatalogoForm;
import pe.isil.sismos.dto.ReporteDanoForm;
import pe.isil.sismos.dto.ResultadoImportacion;
import pe.isil.sismos.dto.SismoForm;
import pe.isil.sismos.model.*;
import pe.isil.sismos.repository.*;

/**
 * Cargas masivas. Cada archivo se procesa en una sola transacción: se valida completo y, si una fila
 * falla, no se guarda ninguna. Volver a cargar el mismo archivo no duplica registros.
 */
@Service
public class ImportacionService {
    static final int MAX_BYTES = 5 * 1024 * 1024;
    private static final int MAX_ERRORES = 40;
    /** Nota al pie del archivo oficial, por ejemplo «1/ SU CAPITAL LEGAL ES PUEBLO LIBRE, DE HECHO SAN JUAN». */
    private static final Pattern NOTA = Pattern.compile("^(\\d+)\\s*/\\s*(.+)$");
    /** Capital con referencia a una nota, por ejemplo «SAN JUAN /1». */
    private static final Pattern MARCA = Pattern.compile("^(.*?)\\s*/\\s*(\\d+)$");
    private static final List<String> CABECERA_UBIGEO = List.of("IDDIST", "NOMBDEP", "NOMBPROV", "NOMBDIST",
            "NOM_CAPITAL(LEGAL)", "COD_REG_NAT", "REGIONNATURAL");
    private static final List<String> CABECERA_ALERTA = List.of("codigo", "nombre", "color", "prioridad", "descripcion", "estado");
    private static final List<String> CABECERA_DANO = List.of("codigo", "nombre", "sector", "descripcion", "estado");
    private static final List<String> CABECERA_SISMO = List.of("codigo", "fecha_hora", "magnitud", "profundidad_km",
            "referencia", "ubigeo", "tipo_alerta", "canal", "estado", "latitud", "longitud", "observaciones");
    /** Variante EI: la columna final opcional vincula el evento con una estación de monitoreo por su código. */
    private static final List<String> CABECERA_SISMO_ESTACION = List.of("codigo", "fecha_hora", "magnitud", "profundidad_km",
            "referencia", "ubigeo", "tipo_alerta", "canal", "estado", "latitud", "longitud", "observaciones", "estacion");
    private static final List<String> CABECERA_REPORTE = List.of("sismo", "tipo_dano", "cantidad_afectada", "descripcion");
    private static final List<String> CABECERA_ESTACION = List.of("codigo", "nombre", "ubigeo", "latitud", "longitud", "estado");
    private static final DateTimeFormatter FECHA_HORA = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm[:ss]");
    /**
     * Avance de la carga en curso. Cada hilo de importación tiene su propio valor: el hilo HTTP no lo ve
     * y dos cargas simultáneas no comparten contador.
     */
    private static final ThreadLocal<ProgresoImportacion> PROGRESO = ThreadLocal.withInitial(() -> ProgresoImportacion.NINGUNO);

    private final CatalogoService catalogos;
    private final SismoService sismos;
    private final ReporteDanoService danos;
    private final UbigeoRepository ubigeos;
    private final TipoAlertaRepository alertas;
    private final TipoDanoRepository tiposDano;
    private final SismoRepository sismoRepo;
    private final ReporteDanoRepository danoRepo;
    private final ImportacionRepository historial;
    private final BitacoraService bitacora;
    private final EstacionService estacionService;
    private final EstacionRepository estacionRepo;

    public ImportacionService(CatalogoService catalogos, SismoService sismos, ReporteDanoService danos,
                              UbigeoRepository ubigeos, TipoAlertaRepository alertas, TipoDanoRepository tiposDano,
                              SismoRepository sismoRepo, ReporteDanoRepository danoRepo, ImportacionRepository historial,
                              BitacoraService bitacora, EstacionService estacionService, EstacionRepository estacionRepo) {
        this.estacionService = estacionService;
        this.estacionRepo = estacionRepo;
        this.catalogos = catalogos;
        this.sismos = sismos;
        this.danos = danos;
        this.ubigeos = ubigeos;
        this.alertas = alertas;
        this.tiposDano = tiposDano;
        this.sismoRepo = sismoRepo;
        this.danoRepo = danoRepo;
        this.historial = historial;
        this.bitacora = bitacora;
    }

    private record Texto(String contenido, String codificacion) {
    }

    private record Conteo(int total, int nuevos, int existentes, int notas, int blancos, long departamentos, long provincias) {
    }

    private static final class FilaUbigeo {
        int linea;
        String codigo, distrito, departamento, provincia, capital, nota;
        Integer referenciaNota;
        RegionNatural region;
    }

    /** Acumula observaciones con un límite para no saturar la pantalla. */
    private static final class Errores {
        final List<String> lista = new ArrayList<>();
        int adicionales;

        void add(String mensaje) {
            if (lista.size() < MAX_ERRORES) {
                lista.add(mensaje);
            } else {
                adicionales++;
            }
        }

        void lanzarSiHay() {
            if (!lista.isEmpty()) {
                List<String> todos = new ArrayList<>(lista);
                if (adicionales > 0) {
                    todos.add("… y " + adicionales + " observación(es) más.");
                }
                throw new ImportacionException(todos);
            }
        }
    }

    /**
     * Misma carga transaccional, informando el avance fila por fila. La usa el hilo de importación en
     * segundo plano para alimentar la barra de progreso; el resultado y las reglas no cambian.
     */
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public ResultadoImportacion importar(String tipoTexto, String nombreArchivo, byte[] bytes, ProgresoImportacion progreso) {
        PROGRESO.set(progreso == null ? ProgresoImportacion.NINGUNO : progreso);
        try {
            return importar(tipoTexto, nombreArchivo, bytes);
        } finally {
            PROGRESO.remove();
        }
    }

    private static void avanzar(int procesadas, int total) {
        PROGRESO.get().avanzar(Math.max(0, procesadas), Math.max(0, total));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public ResultadoImportacion importar(String tipoTexto, String nombreArchivo, byte[] bytes) {
        TipoImportacion tipo = tipo(tipoTexto);
        String archivo = nombreArchivo(nombreArchivo);
        try {
            if (bytes == null || bytes.length == 0) {
                throw new ImportacionException(List.of("Selecciona un archivo CSV con datos."));
            }
            if (bytes.length > MAX_BYTES) {
                throw new ImportacionException(List.of("El archivo supera el máximo de 5 MB."));
            }
            Texto texto = decodificar(bytes);
            Conteo c = switch (tipo) {
                case UBIGEO -> importarUbigeos(texto.contenido());
                case ALERTA -> importarCatalogo("alertas", CABECERA_ALERTA, texto.contenido());
                case DANO -> importarCatalogo("danos", CABECERA_DANO, texto.contenido());
                case ESTACION -> importarEstaciones(texto.contenido());
                case SISMO -> importarSismos(texto.contenido());
                case REPORTE_DANO -> importarReportes(texto.contenido());
            };
            String sha = sha256(bytes);
            Importacion registro = new Importacion();
            registro.setFecha(LocalDateTime.now(SismoService.LIMA));
            registro.setUsuario(UsuarioActual.nombre());
            registro.setTipo(tipo);
            registro.setArchivo(archivo);
            registro.setSha256(sha);
            registro.setCodificacion(texto.codificacion());
            registro.setFilasLeidas(c.total());
            registro.setRegistrosNuevos(c.nuevos());
            registro.setRegistrosExistentes(c.existentes());
            registro.setNotas(c.notas());
            historial.save(registro);
            bitacora.registrar(AccionBitacora.IMPORTACION, "IMPORTACION", tipo.name(),
                    archivo + " · " + c.total() + " filas, " + c.nuevos() + " nuevas, " + c.existentes() + " ya existentes");
            return new ResultadoImportacion(tipo, archivo, texto.codificacion(), sha, c.total(), c.nuevos(), c.existentes(),
                    c.notas(), c.blancos(), c.departamentos(), c.provincias());
        } catch (ImportacionException e) {
            bitacora.registrarAparte(UsuarioActual.nombre(), AccionBitacora.IMPORTACION_RECHAZADA, "IMPORTACION", tipo.name(),
                    archivo + " · " + e.getErrores().size() + " observación(es): " + e.getErrores().getFirst());
            throw e;
        }
    }

    // ---------------------------------------------------------------- ubigeos oficiales

    private Conteo importarUbigeos(String contenido) {
        String primeraLinea = contenido.lines().findFirst().orElse("");
        char separador = primeraLinea.indexOf(';') >= 0 ? ';' : ',';
        List<CSVRecord> registros = leer(contenido, separador);
        if (registros.isEmpty()) {
            throw new ImportacionException(List.of("El archivo está vacío."));
        }
        List<String> cabecera = registros.getFirst().stream()
                .map(v -> v.replaceAll("\\s+", "").toUpperCase(Locale.ROOT)).toList();
        if (!cabecera.equals(CABECERA_UBIGEO)) {
            throw new ImportacionException(List.of("La cabecera debe ser la del archivo oficial: "
                    + TipoImportacion.UBIGEO.getCabecera() + ". Verifica que elegiste el tipo de archivo correcto."));
        }
        Errores errores = new Errores();
        Map<String, FilaUbigeo> filas = new LinkedHashMap<>();
        Map<Integer, String> notas = new LinkedHashMap<>();
        Map<String, String> departamentos = new HashMap<>();
        Map<String, String> provincias = new HashMap<>();
        int blancos = 0;
        for (int i = 1; i < registros.size(); i++) {
            avanzar(i - 1, registros.size() - 1);
            CSVRecord r = registros.get(i);
            String fila = "Fila " + r.getRecordNumber() + ": ";
            List<String> c = r.stream().map(String::trim).toList();
            if (c.stream().allMatch(String::isEmpty)) {
                blancos++;
                continue;
            }
            if (c.size() != CABECERA_UBIGEO.size()) {
                errores.add(fila + "tiene " + c.size() + " columnas; se esperaban 7.");
                continue;
            }
            if (c.get(0).isEmpty()) {
                Matcher nota = NOTA.matcher(c.get(4));
                boolean soloNota = nota.matches() && c.get(1).isEmpty() && c.get(2).isEmpty() && c.get(3).isEmpty()
                        && c.get(5).isEmpty() && c.get(6).isEmpty();
                if (!soloNota) {
                    errores.add(fila + "falta el código IDDIST.");
                } else {
                    int numero = Integer.parseInt(nota.group(1));
                    String texto = numero + "/ " + nota.group(2).trim().replaceAll("\\s+", " ");
                    if (notas.putIfAbsent(numero, texto) != null) {
                        errores.add(fila + "la nota " + numero + "/ está repetida.");
                    }
                }
                continue;
            }
            String codigo = c.get(0);
            if (!codigo.matches("\\d{6}")) {
                errores.add(fila + "el código IDDIST «" + codigo + "» debe tener 6 dígitos.");
                continue;
            }
            if (filas.containsKey(codigo)) {
                errores.add(fila + "el código " + codigo + " se repite en el archivo.");
                continue;
            }
            String dep = Validacion.nombreOficial(c.get(1));
            String prov = Validacion.nombreOficial(c.get(2));
            String dist = Validacion.nombreOficial(c.get(3));
            String capital = Validacion.nombreOficial(c.get(4));
            if (dep.isEmpty() || prov.isEmpty() || dist.isEmpty()) {
                errores.add(fila + "departamento, provincia y distrito son obligatorios.");
                continue;
            }
            if (dep.length() > 60 || prov.length() > 60 || dist.length() > 100 || capital.length() > 100) {
                errores.add(fila + "un nombre supera la longitud permitida.");
                continue;
            }
            Optional<RegionNatural> region = RegionNatural.desdeArchivo(c.get(5), Validacion.nombreOficial(c.get(6)));
            if (region.isEmpty()) {
                errores.add(fila + "la región natural «" + c.get(5) + " " + c.get(6)
                        + "» no es válida (1 COSTA, 2 SIERRA, 3 SELVA ALTA o 4 SELVA BAJA).");
                continue;
            }
            String depPrevio = departamentos.putIfAbsent(codigo.substring(0, 2), dep);
            if (depPrevio != null && !depPrevio.equals(dep)) {
                errores.add(fila + "el código " + codigo.substring(0, 2) + " ya corresponde a " + depPrevio + "; la fila indica " + dep + ".");
                continue;
            }
            String provPrevia = provincias.putIfAbsent(codigo.substring(0, 4), prov);
            if (provPrevia != null && !provPrevia.equals(prov)) {
                errores.add(fila + "el código " + codigo.substring(0, 4) + " ya corresponde a la provincia " + provPrevia + "; la fila indica " + prov + ".");
                continue;
            }
            FilaUbigeo f = new FilaUbigeo();
            f.linea = (int) r.getRecordNumber();
            f.codigo = codigo;
            f.distrito = dist;
            f.departamento = dep;
            f.provincia = prov;
            f.region = region.get();
            Matcher marca = MARCA.matcher(capital);
            if (marca.matches()) {
                f.capital = marca.group(1).trim();
                f.referenciaNota = Integer.valueOf(marca.group(2));
            } else {
                f.capital = capital;
            }
            if (f.capital.isEmpty()) {
                f.capital = null;
            }
            filas.put(codigo, f);
        }
        for (FilaUbigeo f : filas.values()) {
            if (f.referenciaNota != null) {
                f.nota = notas.get(f.referenciaNota);
                if (f.nota == null) {
                    errores.add("Fila " + f.linea + ": la capital remite a la nota " + f.referenciaNota + "/, que no figura al final del archivo.");
                }
            }
        }
        if (filas.isEmpty()) {
            errores.add("El archivo tiene cabecera, pero no contiene distritos.");
        }
        errores.lanzarSiHay();

        // Comparación con la base: los idénticos se omiten y cualquier conflicto cancela la carga completa.
        Map<String, Ubigeo> base = new HashMap<>();
        Map<String, String> depBase = new HashMap<>();
        Map<String, String> provBase = new HashMap<>();
        for (Ubigeo u : ubigeos.findAll()) {
            base.put(u.getCodigo(), u);
            depBase.putIfAbsent(u.getCodigoDepartamento(), u.getDepartamento());
            provBase.putIfAbsent(u.getCodigoProvincia(), u.getProvincia());
        }
        List<Ubigeo> nuevos = new ArrayList<>();
        int existentes = 0;
        for (FilaUbigeo f : filas.values()) {
            Ubigeo actual = base.get(f.codigo);
            if (actual != null) {
                if (igual(actual, f)) {
                    existentes++;
                } else {
                    errores.add("Fila " + f.linea + ": el código " + f.codigo + " ya existe con datos diferentes. "
                            + "Revisa el catálogo antes de volver a cargar.");
                }
                continue;
            }
            String depActual = depBase.get(f.codigo.substring(0, 2));
            String provActual = provBase.get(f.codigo.substring(0, 4));
            if (depActual != null && !depActual.equals(f.departamento)) {
                errores.add("Fila " + f.linea + ": en la base el código " + f.codigo.substring(0, 2) + " corresponde a " + depActual + ".");
                continue;
            }
            if (provActual != null && !provActual.equals(f.provincia)) {
                errores.add("Fila " + f.linea + ": en la base el código " + f.codigo.substring(0, 4) + " corresponde a " + provActual + ".");
                continue;
            }
            Ubigeo u = new Ubigeo();
            u.setCodigo(f.codigo);
            u.setNombre(f.distrito);
            u.setDepartamento(f.departamento);
            u.setProvincia(f.provincia);
            u.setCapital(f.capital);
            u.setNota(f.nota);
            u.setRegionNatural(f.region);
            u.setEstado(EstadoMaestro.ACTIVO);
            nuevos.add(u);
        }
        errores.lanzarSiHay();
        ubigeos.saveAll(nuevos);
        ubigeos.flush();
        return new Conteo(filas.size(), nuevos.size(), existentes, notas.size(), blancos, departamentos.size(), provincias.size());
    }

    private static boolean igual(Ubigeo u, FilaUbigeo f) {
        return u.getNombre().equals(f.distrito) && u.getDepartamento().equals(f.departamento)
                && u.getProvincia().equals(f.provincia) && Objects.equals(u.getCapital(), f.capital)
                && Objects.equals(u.getNota(), f.nota) && u.getRegionNatural() == f.region;
    }

    // ---------------------------------------------------------------- tipos de alerta y de daño

    private Conteo importarCatalogo(String catalogo, List<String> esperada, String contenido) {
        List<CSVRecord> registros = leer(contenido, ',');
        verificarCabecera(registros, esperada);
        Errores errores = new Errores();
        Set<String> codigos = new HashSet<>();
        int total = 0, nuevos = 0, existentes = 0;
        for (int i = 1; i < registros.size(); i++) {
            avanzar(i - 1, registros.size() - 1);
            CSVRecord r = registros.get(i);
            String fila = "Fila " + r.getRecordNumber() + ": ";
            if (vacia(r)) {
                continue;
            }
            total++;
            if (r.size() != esperada.size()) {
                errores.add(fila + "la cantidad de columnas no coincide con la cabecera.");
                continue;
            }
            CatalogoForm f = new CatalogoForm();
            f.setCodigo(Validacion.codigo(r.get(0)));
            f.setNombre(Validacion.limpiar(r.get(1)));
            if (!codigos.add(f.getCodigo())) {
                errores.add(fila + "el código " + f.getCodigo() + " se repite dentro del archivo.");
                continue;
            }
            try {
                if (catalogo.equals("alertas")) {
                    f.setColor(r.get(2).trim());
                    f.setPrioridad(entero(r.get(3), "prioridad", "La prioridad debe ser un entero mayor que cero."));
                    f.setDescripcion(r.get(4).trim());
                    f.setEstado(r.get(5).trim());
                } else {
                    f.setSector(r.get(2).trim());
                    f.setDescripcion(r.get(3).trim());
                    f.setEstado(r.get(4).trim());
                }
                Optional<? extends CatalogoMaestro> existente = catalogos.buscarCodigo(catalogo, f.getCodigo());
                if (existente.isPresent()) {
                    if (!iguales(catalogo, catalogos.formulario(existente.get()), f)) {
                        throw new ReglaNegocioException("el código " + f.getCodigo()
                                + " ya existe con datos diferentes. Corrige el archivo o edita el registro desde el catálogo.");
                    }
                    existentes++;
                    continue;
                }
                catalogos.guardar(catalogo, null, f);
                nuevos++;
            } catch (ReglaNegocioException e) {
                errores.add(fila + e.getMessage());
            }
        }
        if (total == 0) {
            errores.add("El archivo tiene cabecera, pero no contiene registros.");
        }
        errores.lanzarSiHay();
        return new Conteo(total, nuevos, existentes, 0, 0, 0, 0);
    }

    private static boolean iguales(String tipo, CatalogoForm a, CatalogoForm b) {
        if (!Objects.equals(a.getCodigo(), b.getCodigo()) || !Objects.equals(a.getNombre(), b.getNombre())
                || !Objects.equals(a.getEstado(), b.getEstado())) {
            return false;
        }
        return switch (tipo) {
            case "alertas" -> Objects.equals(a.getColor(), b.getColor()) && Objects.equals(a.getPrioridad(), b.getPrioridad())
                    && Objects.equals(a.getDescripcion(), b.getDescripcion());
            default -> Objects.equals(a.getSector(), b.getSector()) && Objects.equals(a.getDescripcion(), b.getDescripcion());
        };
    }

    // ---------------------------------------------------------------- estaciones de monitoreo

    private Conteo importarEstaciones(String contenido) {
        List<CSVRecord> registros = leer(contenido, ',');
        verificarCabecera(registros, CABECERA_ESTACION);
        Map<String, Ubigeo> porUbigeo = new HashMap<>();
        ubigeos.findAll().forEach(u -> porUbigeo.put(u.getCodigo(), u));
        Errores errores = new Errores();
        Set<String> codigos = new HashSet<>();
        int total = 0, nuevos = 0, existentes = 0;
        for (int i = 1; i < registros.size(); i++) {
            avanzar(i - 1, registros.size() - 1);
            CSVRecord r = registros.get(i);
            String fila = "Fila " + r.getRecordNumber() + ": ";
            if (vacia(r)) {
                continue;
            }
            total++;
            if (r.size() != CABECERA_ESTACION.size()) {
                errores.add(fila + "la cantidad de columnas no coincide con la cabecera.");
                continue;
            }
            String codigo = Validacion.codigo(r.get(0));
            if (!codigos.add(codigo)) {
                errores.add(fila + "el código " + codigo + " se repite dentro del archivo.");
                continue;
            }
            try {
                Ubigeo ubigeo = porUbigeo.get(r.get(2).trim());
                if (ubigeo == null) {
                    throw new ReglaNegocioException("ubigeoId", "el ubigeo «" + r.get(2).trim()
                            + "» no existe. Importa primero el archivo oficial de ubigeos.");
                }
                String estadoTexto = Validacion.limpiar(r.get(5)).toUpperCase(Locale.ROOT);
                if (!estadoTexto.equals("ACTIVO") && !estadoTexto.equals("INACTIVO")) {
                    throw new ReglaNegocioException("estado", "el estado debe ser ACTIVO o INACTIVO.");
                }
                EstadoMaestro estado = EstadoMaestro.valueOf(estadoTexto);
                pe.isil.sismos.dto.EstacionForm f = new pe.isil.sismos.dto.EstacionForm();
                f.setCodigo(codigo);
                f.setNombre(Validacion.limpiar(r.get(1)));
                f.setUbigeoId(ubigeo.getId());
                f.setDepartamento(ubigeo.getCodigoDepartamento());
                f.setProvincia(ubigeo.getCodigoProvincia());
                f.setLatitud(decimal(r.get(3), "latitud", true));
                f.setLongitud(decimal(r.get(4), "longitud", true));
                Optional<Estacion> existente = estacionRepo.findByCodigo(codigo);
                if (existente.isPresent()) {
                    Estacion e = existente.get();
                    boolean misma = e.getNombre().equals(f.getNombre()) && e.getUbigeo().getId().equals(ubigeo.getId())
                            && e.getLatitud().compareTo(f.getLatitud()) == 0 && e.getLongitud().compareTo(f.getLongitud()) == 0
                            && e.getEstado() == estado;
                    if (!misma) {
                        throw new ReglaNegocioException("el código " + codigo + " ya existe con datos diferentes.");
                    }
                    existentes++;
                    continue;
                }
                Estacion guardada = estacionService.guardar(null, f);
                if (estado == EstadoMaestro.INACTIVO) {
                    estacionService.cambiarEstado(guardada.getId(), EstadoMaestro.INACTIVO);
                }
                nuevos++;
            } catch (ReglaNegocioException e) {
                errores.add(fila + e.getMessage());
            }
        }
        if (total == 0) {
            errores.add("El archivo tiene cabecera, pero no contiene estaciones.");
        }
        errores.lanzarSiHay();
        return new Conteo(total, nuevos, existentes, 0, 0, 0, 0);
    }

    // ---------------------------------------------------------------- reportes sísmicos

    private Conteo importarSismos(String contenido) {
        List<CSVRecord> registros = leer(contenido, ',');
        boolean conEstacion = !registros.isEmpty() && registros.getFirst().size() == CABECERA_SISMO_ESTACION.size();
        List<String> cabecera = conEstacion ? CABECERA_SISMO_ESTACION : CABECERA_SISMO;
        verificarCabecera(registros, cabecera);
        Map<String, Estacion> porEstacion = new HashMap<>();
        if (conEstacion) {
            estacionRepo.findAll().forEach(e -> porEstacion.put(e.getCodigo(), e));
        }
        Map<String, Ubigeo> porUbigeo = new HashMap<>();
        ubigeos.findAll().forEach(u -> porUbigeo.put(u.getCodigo(), u));
        Map<String, TipoAlerta> porAlerta = new HashMap<>();
        alertas.findAll().forEach(a -> porAlerta.put(a.getCodigo(), a));
        Errores errores = new Errores();
        Set<String> codigos = new HashSet<>();
        int total = 0, nuevos = 0, existentes = 0;
        for (int i = 1; i < registros.size(); i++) {
            avanzar(i - 1, registros.size() - 1);
            CSVRecord r = registros.get(i);
            String fila = "Fila " + r.getRecordNumber() + ": ";
            if (vacia(r)) {
                continue;
            }
            total++;
            if (r.size() != cabecera.size()) {
                errores.add(fila + "la cantidad de columnas no coincide con la cabecera.");
                continue;
            }
            String codigo = Validacion.codigo(r.get(0));
            if (!codigos.add(codigo)) {
                errores.add(fila + "el código " + codigo + " se repite dentro del archivo.");
                continue;
            }
            try {
                SismoForm f = new SismoForm();
                f.setCodigo(codigo);
                f.setFechaHora(fechaHora(r.get(1)));
                f.setMagnitud(decimal(r.get(2), "magnitud", true));
                f.setProfundidadKm(decimal(r.get(3), "profundidadKm", true));
                f.setReferencia(r.get(4).trim());
                Ubigeo ubigeo = porUbigeo.get(r.get(5).trim());
                if (ubigeo == null) {
                    throw new ReglaNegocioException("ubigeoId", "el ubigeo «" + r.get(5).trim()
                            + "» no existe. Importa primero el archivo oficial de ubigeos.");
                }
                f.setUbigeoId(ubigeo.getId());
                TipoAlerta alerta = porAlerta.get(Validacion.codigo(r.get(6)));
                if (alerta == null) {
                    throw new ReglaNegocioException("tipoAlertaId", "el tipo de alerta «" + r.get(6).trim() + "» no existe.");
                }
                f.setTipoAlertaId(alerta.getId());
                f.setCanal(Validacion.codigo(r.get(7)));
                f.setEstado(Validacion.codigo(r.get(8)));
                f.setLatitud(decimal(r.get(9), "latitud", false));
                f.setLongitud(decimal(r.get(10), "longitud", false));
                f.setObservaciones(r.get(11).trim());
                String codigoEstacion = conEstacion ? Validacion.codigo(r.get(12)) : "";
                if (!codigoEstacion.isEmpty()) {
                    Estacion estacion = porEstacion.get(codigoEstacion);
                    if (estacion == null || !estacion.isActivo()) {
                        throw new ReglaNegocioException("estacionId", "la estación «" + codigoEstacion
                                + "» no existe o está inactiva. Importa primero las estaciones de monitoreo.");
                    }
                    f.setEstacionId(estacion.getId());
                }
                Optional<Sismo> existente = sismoRepo.findByCodigo(codigo);
                if (existente.isPresent()) {
                    Sismo s = existente.get();
                    boolean mismoEvento = s.getFechaHora().equals(f.getFechaHora())
                            && s.getMagnitud().compareTo(f.getMagnitud()) == 0
                            && s.getProfundidadKm().compareTo(f.getProfundidadKm()) == 0
                            && s.getUbigeo().getId().equals(ubigeo.getId())
                            && s.getTipoAlerta().getId().equals(alerta.getId())
                            && s.getReferencia().equals(f.getReferencia())
                            && s.getCanal().name().equals(f.getCanal())
                            && s.getEstado().name().equals(f.getEstado())
                            && mismoDecimal(s.getLatitud(), f.getLatitud())
                            && mismoDecimal(s.getLongitud(), f.getLongitud())
                            && Validacion.limpiar(s.getObservaciones()).equals(Validacion.limpiar(f.getObservaciones()))
                            && Objects.equals(s.getEstacion() == null ? null : s.getEstacion().getId(), f.getEstacionId());
                    if (!mismoEvento) {
                        throw new ReglaNegocioException("el código " + codigo + " ya existe con datos diferentes.");
                    }
                    existentes++;
                    continue;
                }
                sismos.crearImportado(f);
                nuevos++;
            } catch (ReglaNegocioException e) {
                errores.add(fila + e.getMessage());
            }
        }
        if (total == 0) {
            errores.add("El archivo tiene cabecera, pero no contiene reportes.");
        }
        errores.lanzarSiHay();
        return new Conteo(total, nuevos, existentes, 0, 0, 0, 0);
    }

    // ---------------------------------------------------------------- reportes de daño

    private Conteo importarReportes(String contenido) {
        List<CSVRecord> registros = leer(contenido, ',');
        verificarCabecera(registros, CABECERA_REPORTE);
        Map<String, TipoDano> porTipo = new HashMap<>();
        tiposDano.findAll().forEach(t -> porTipo.put(t.getCodigo(), t));
        Errores errores = new Errores();
        Set<String> claves = new HashSet<>();
        int total = 0, nuevos = 0, existentes = 0;
        for (int i = 1; i < registros.size(); i++) {
            avanzar(i - 1, registros.size() - 1);
            CSVRecord r = registros.get(i);
            String fila = "Fila " + r.getRecordNumber() + ": ";
            if (vacia(r)) {
                continue;
            }
            total++;
            if (r.size() != CABECERA_REPORTE.size()) {
                errores.add(fila + "la cantidad de columnas no coincide con la cabecera.");
                continue;
            }
            try {
                String codigoSismo = Validacion.codigo(r.get(0));
                Sismo sismo = sismoRepo.findByCodigo(codigoSismo).filter(Sismo::isActivo)
                        .orElseThrow(() -> new ReglaNegocioException("el sismo «" + codigoSismo + "» no existe o fue dado de baja."));
                TipoDano tipo = porTipo.get(Validacion.codigo(r.get(1)));
                if (tipo == null) {
                    throw new ReglaNegocioException("el tipo de daño «" + r.get(1).trim() + "» no existe.");
                }
                ReporteDanoForm f = new ReporteDanoForm();
                f.setTipoDanoId(tipo.getId());
                f.setCantidadAfectada(entero(r.get(2), "cantidadAfectada", "La cantidad debe ser un entero mayor que cero."));
                f.setDescripcion(r.get(3).trim());
                String clave = sismo.getId() + "|" + tipo.getId() + "|" + f.getCantidadAfectada() + "|" + f.getDescripcion();
                if (!claves.add(clave)) {
                    throw new ReglaNegocioException("el reporte se repite dentro del archivo.");
                }
                if (danoRepo.existsBySismoIdAndTipoDanoIdAndCantidadAfectadaAndDescripcion(sismo.getId(), tipo.getId(),
                        f.getCantidadAfectada(), f.getDescripcion())) {
                    existentes++;
                    continue;
                }
                danos.registrarImportado(sismo.getId(), f);
                nuevos++;
            } catch (ReglaNegocioException e) {
                errores.add(fila + e.getMessage());
            }
        }
        if (total == 0) {
            errores.add("El archivo tiene cabecera, pero no contiene reportes de daño.");
        }
        errores.lanzarSiHay();
        return new Conteo(total, nuevos, existentes, 0, 0, 0, 0);
    }

    // ---------------------------------------------------------------- utilidades

    /** Acepta UTF-8 (con o sin BOM) y, si no lo es, Windows-1252/ISO-8859-1 como el archivo oficial. */
    static Texto decodificar(byte[] bytes) {
        try {
            String s = StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(bytes)).toString();
            return new Texto(s.startsWith("﻿") ? s.substring(1) : s, "UTF-8");
        } catch (CharacterCodingException e) {
            String s = new String(bytes, Charset.forName("windows-1252"));
            if (s.indexOf('�') >= 0) {
                throw new ImportacionException(List.of("No se pudo reconocer la codificación. Guarda el archivo como UTF-8 o ANSI (Windows-1252)."));
            }
            return new Texto(s, "Windows-1252 (ISO-8859-1)");
        }
    }

    private static List<CSVRecord> leer(String contenido, char separador) {
        CSVFormat formato = CSVFormat.DEFAULT.builder().setDelimiter(separador).setIgnoreEmptyLines(true).setTrim(false).build();
        try (CSVParser parser = CSVParser.parse(contenido, formato)) {
            return parser.getRecords();
        } catch (IOException | UncheckedIOException | IllegalArgumentException | IllegalStateException e) {
            throw new ImportacionException(List.of("No se pudo leer el CSV. Verifica el separador y que las comillas estén cerradas."));
        }
    }

    private static void verificarCabecera(List<CSVRecord> registros, List<String> esperada) {
        if (registros.isEmpty()) {
            throw new ImportacionException(List.of("El archivo está vacío."));
        }
        List<String> cabecera = registros.getFirst().stream().map(v -> v.trim().toLowerCase(Locale.ROOT)).toList();
        if (!cabecera.equals(esperada)) {
            throw new ImportacionException(List.of("La cabecera debe ser exactamente: " + String.join(",", esperada)
                    + ". Usa el archivo que corresponde al tipo seleccionado."));
        }
    }

    private static boolean vacia(CSVRecord r) {
        return r.stream().allMatch(v -> v == null || v.isBlank());
    }

    private static LocalDateTime fechaHora(String valor) {
        try {
            return LocalDateTime.parse(valor.trim().replace('T', ' '), FECHA_HORA);
        } catch (DateTimeParseException e) {
            throw new ReglaNegocioException("fechaHora", "la fecha y hora deben tener el formato AAAA-MM-DD HH:MM.");
        }
    }

    private static BigDecimal decimal(String valor, String campo, boolean obligatorio) {
        String limpio = valor == null ? "" : valor.trim();
        if (limpio.isEmpty()) {
            if (obligatorio) {
                throw new ReglaNegocioException(campo, "falta el valor de " + campo + ".");
            }
            return null;
        }
        try {
            return new BigDecimal(limpio);
        } catch (NumberFormatException e) {
            throw new ReglaNegocioException(campo, "«" + limpio + "» no es un número válido para " + campo + ".");
        }
    }

    private static boolean mismoDecimal(BigDecimal a, BigDecimal b) {
        return a == null ? b == null : b != null && a.compareTo(b) == 0;
    }

    private static Integer entero(String valor, String campo, String mensaje) {
        try {
            return Integer.valueOf(valor.trim());
        } catch (NumberFormatException e) {
            throw new ReglaNegocioException(campo, mensaje);
        }
    }

    static TipoImportacion tipo(String texto) {
        try {
            return TipoImportacion.valueOf(Validacion.limpiar(texto));
        } catch (IllegalArgumentException e) {
            throw new ImportacionException(List.of("Selecciona el tipo de archivo que vas a cargar."));
        }
    }

    static String nombreArchivo(String nombre) {
        String limpio = Validacion.limpiar(nombre).replace('\\', '/');
        limpio = limpio.substring(limpio.lastIndexOf('/') + 1);
        if (limpio.isEmpty()) {
            return "archivo.csv";
        }
        return limpio.length() > 200 ? limpio.substring(0, 200) : limpio;
    }

    private static String sha256(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
