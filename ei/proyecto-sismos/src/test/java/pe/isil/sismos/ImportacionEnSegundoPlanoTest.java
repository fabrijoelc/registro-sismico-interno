package pe.isil.sismos;

import java.time.Duration;
import java.time.Instant;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import pe.isil.sismos.service.ImportacionEnSegundoPlano;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@WithMockUser(username = "admin", roles = "ADMIN")
class ImportacionEnSegundoPlanoTest extends SoportePruebas {
    private static final String TRABAJOS = "/importaciones/trabajos";
    private static final String UBIGEO_VALIDO = "150101;LIMA;LIMA;LIMA;LIMA;1;COSTA\n";

    @Autowired MockMvc mvc;

    @Test
    void colaDeImportacionCompletaCargaEnHiloDedicadoYConservaAutor() throws Exception {
        mvc.perform(get("/importaciones")).andExpect(status().isOk())
                .andExpect(content().string(containsString("formaction=\"" + TRABAJOS + "\"")));

        String url = enviarCsv(CABECERA + UBIGEO_VALIDO);
        assertThat(enviarCsv(CABECERA + UBIGEO_VALIDO)).as("un doble clic reutiliza la carga ya solicitada").isEqualTo(url);
        var trabajo = esperarResultado(url);
        assertThat(enviarCsv(CABECERA + UBIGEO_VALIDO)).as("reenvío inmediato tras completar").isEqualTo(url);

        assertThat(trabajo.estado()).isEqualTo(ImportacionEnSegundoPlano.Estado.COMPLETADO);
        assertThat(trabajo.hilo()).startsWith("sismos-csv-").isNotEqualTo(Thread.currentThread().getName());
        assertThat(trabajo.resultado().importados()).isOne();
        assertThat(ubigeos.findByCodigo("150101")).isPresent();
        assertThat(importacionRepo.findAll()).singleElement().satisfies(registro ->
                assertThat(registro.getUsuario()).isEqualTo("admin"));

        mvc.perform(get(url)).andExpect(status().isOk())
                .andExpect(content().string(containsString("data-estado-trabajo=\"COMPLETADO\"")))
                .andExpect(content().string(containsString("Resultado de la carga")));
        mvc.perform(get(url + "/estado")).andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("COMPLETADO"))
                .andExpect(jsonPath("$.enCurso").value(false));
    }

    @Test
    void rechazaCsvInvalidoSinGuardarFilasYProtegeEstadoPorRol() throws Exception {
        String url = enviarCsv(CABECERA + UBIGEO_VALIDO + "2;INVALIDO;INVALIDO;INVALIDO;INVALIDO;1;COSTA\n");
        var trabajo = esperarResultado(url);

        assertThat(trabajo.estado()).isEqualTo(ImportacionEnSegundoPlano.Estado.RECHAZADO);
        assertThat(trabajo.observaciones()).anyMatch(texto -> texto.contains("Fila 3"));
        assertThat(ubigeos.count()).isZero();
        assertThat(importacionRepo.count()).isZero();
        mvc.perform(get(url)).andExpect(status().isOk())
                .andExpect(content().string(containsString("No se guardaron filas de este archivo.")));
        mvc.perform(get(url + "/estado").with(user("operador").roles("OPERADOR")))
                .andExpect(status().isForbidden());
    }

    private String enviarCsv(String datos) throws Exception {
        var archivo = new MockMultipartFile("archivo", "ubicaciones.csv", "text/csv", bytes(datos));
        return mvc.perform(multipart(TRABAJOS).file(archivo).param("tipo", "UBIGEO").with(csrf()))
                .andExpect(status().is3xxRedirection()).andReturn().getResponse().getRedirectedUrl();
    }

    private ImportacionEnSegundoPlano.Trabajo esperarResultado(String url) throws Exception {
        Instant limite = Instant.now().plus(Duration.ofSeconds(10));
        do {
            String json = mvc.perform(get(url + "/estado")).andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsString();
            if (Boolean.FALSE.equals(JsonPath.read(json, "$.enCurso"))) {
                var vista = mvc.perform(get(url)).andExpect(status().isOk()).andReturn().getModelAndView();
                return (ImportacionEnSegundoPlano.Trabajo) vista.getModel().get("trabajo");
            }
            Thread.sleep(50);
        } while (Instant.now().isBefore(limite));
        throw new AssertionError("La importación no alcanzó un estado final dentro del plazo de prueba.");
    }
}
