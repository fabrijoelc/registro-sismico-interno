package pe.isil.sismos.service;

import com.fasterxml.jackson.databind.JsonNode;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

@Service
public class UsgsService {
    private static final Logger LOG = LoggerFactory.getLogger(UsgsService.class);
    public static final String CONSULTA = "https://earthquake.usgs.gov/fdsnws/event/1/query"
            + "?format=geojson&eventtype=earthquake&minlatitude=-20&maxlatitude=1"
            + "&minlongitude=-84&maxlongitude=-67&minmagnitude=3.5&limit=100&orderby=time";
    private static final Duration VIGENCIA = Duration.ofMinutes(10);
    private static final Duration MAXIMA_ANTIGUEDAD = Duration.ofHours(24);
    private static final Duration ESPERA_TRAS_ERROR = Duration.ofSeconds(30);

    public enum Estado { ACTUAL, EN_CACHE, DESACTUALIZADO, NO_DISPONIBLE }

    public record Evento(String id, String lugar, Instant fecha, double magnitud, double latitud,
                         double longitud, Double profundidadKm) {}

    public record Consulta(Estado estado, Instant consultadoEn, String fuente, List<Evento> eventos) {}

    private final RestClient cliente;
    private Consulta ultima;
    private Instant reintentarDesde = Instant.EPOCH;

    public UsgsService(RestClient.Builder cliente) {
        SimpleClientHttpRequestFactory solicitudes = new SimpleClientHttpRequestFactory();
        solicitudes.setConnectTimeout(Duration.ofSeconds(3));
        solicitudes.setReadTimeout(Duration.ofSeconds(5));
        this.cliente = cliente.requestFactory(solicitudes).build();
    }

    /** Comparte una consulta pública entre usuarios durante su vigencia. */
    public synchronized Consulta consultar() {
        Instant ahora = Instant.now();
        if (reciente(ahora, VIGENCIA)) {
            return responder(Estado.EN_CACHE);
        }
        if (ahora.isBefore(reintentarDesde)) {
            return respuestaTrasError(ahora);
        }
        try {
            JsonNode documento = cliente.get().uri(CONSULTA).accept(MediaType.APPLICATION_JSON)
                    .retrieve().body(JsonNode.class);
            List<Evento> eventos = leerEventos(documento);
            ultima = new Consulta(Estado.ACTUAL, Instant.now(), CONSULTA, eventos);
            return ultima;
        } catch (RuntimeException error) {
            Instant fallidoEn = Instant.now();
            reintentarDesde = fallidoEn.plus(ESPERA_TRAS_ERROR);
            LOG.warn("Consulta USGS no disponible ({})", error.getClass().getSimpleName());
            return respuestaTrasError(fallidoEn);
        }
    }

    private Consulta respuestaTrasError(Instant ahora) {
        if (reciente(ahora, MAXIMA_ANTIGUEDAD)) {
            return responder(Estado.DESACTUALIZADO);
        }
        return new Consulta(Estado.NO_DISPONIBLE, null, CONSULTA, List.of());
    }

    private boolean reciente(Instant ahora, Duration vigencia) {
        return ultima != null && ahora.isBefore(ultima.consultadoEn().plus(vigencia));
    }

    private Consulta responder(Estado estado) {
        return new Consulta(estado, ultima.consultadoEn(), CONSULTA, ultima.eventos());
    }

    static List<Evento> leerEventos(JsonNode documento) {
        if (documento == null) {
            return List.of();
        }
        JsonNode features = documento.path("features");
        if (!features.isArray()) {
            throw new IllegalArgumentException("La respuesta USGS no contiene una colección de eventos.");
        }
        var eventos = new ArrayList<Evento>();
        for (JsonNode feature : features) {
            JsonNode propiedades = feature.path("properties");
            JsonNode coordenadas = feature.path("geometry").path("coordinates");
            double longitud = coordenadas.path(0).asDouble(Double.NaN);
            double latitud = coordenadas.path(1).asDouble(Double.NaN);
            double magnitud = propiedades.path("mag").asDouble(Double.NaN);
            JsonNode fecha = propiedades.path("time");
            String id = feature.path("id").asText();
            if (id.isBlank() || !fecha.isIntegralNumber() || !fecha.canConvertToLong()
                    || Double.isNaN(magnitud) || !(latitud >= -20 && latitud <= 1)
                    || !(longitud >= -84 && longitud <= -67)) {
                continue;
            }
            double profundidad = coordenadas.path(2).asDouble(Double.NaN);
            eventos.add(new Evento(id, propiedades.path("place").asText("Ubicación sin referencia"),
                    Instant.ofEpochMilli(fecha.asLong()), magnitud, latitud, longitud,
                    Double.isFinite(profundidad) ? profundidad : null));
            if (eventos.size() == 100) {
                break;
            }
        }
        return List.copyOf(eventos);
    }
}
