package pe.isil.sismos.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class UsgsServiceTest {
    private final ObjectMapper json = new ObjectMapper();

    @Test
    void interpretaOrdenGeoJsonYDescartaPuntosFueraDeLaConsulta() throws Exception {
        var respuesta = json.readTree("""
                {"features":[
                  {"id":"demo-1","properties":{"mag":4.7,"place":"Ejemplo","time":1735689600000},
                   "geometry":{"coordinates":[-77.1,-12.0,34.2]}},
                  {"id":"demo-2","properties":{"mag":5,"place":"Fuera de la caja","time":1735689600000},
                   "geometry":{"coordinates":[19,-12,51]}},
                  {"id":"demo-3","properties":{"mag":5,"time":1735689600000}}
                ]}
                """);
        var eventos = UsgsService.leerEventos(respuesta);
        assertThat(eventos).singleElement().satisfies(evento -> {
            assertThat(evento.latitud()).isEqualTo(-12);
            assertThat(evento.longitud()).isEqualTo(-77.1);
            assertThat(evento.profundidadKm()).isEqualTo(34.2);
            assertThat(evento.fecha()).isEqualTo(Instant.parse("2025-01-01T00:00:00Z"));
        });
    }

    @Test
    void distingueConsultaSinResultadosDeRespuestaInvalida() throws Exception {
        assertThat(UsgsService.leerEventos(json.readTree("{\"features\":[]}"))).isEmpty();
        assertThat(UsgsService.leerEventos(null)).isEmpty();
        assertThatThrownBy(() -> UsgsService.leerEventos(json.readTree("{\"error\":\"No disponible\"}")))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
