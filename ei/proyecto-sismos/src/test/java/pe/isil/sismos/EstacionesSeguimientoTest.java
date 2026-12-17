package pe.isil.sismos;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import pe.isil.sismos.model.EstadoSismo;
import pe.isil.sismos.model.EstadoMaestro;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class EstacionesSeguimientoTest extends SoportePruebas {
    @Autowired MockMvc mvc;

    @Test
    @WithMockUser(username = "admin", roles = "ADMIN")
    void estacionVinculadaConservaDetalleAlDesactivarse() throws Exception {
        bases();
        Long distrito = ubigeos.findByCodigo("150101").orElseThrow().getId();
        mvc.perform(get("/estaciones/nuevo")).andExpect(status().isOk());
        mvc.perform(post("/estaciones/nuevo").with(csrf())
                .param("codigo", "EI-LIM").param("nombre", "Estación de Lima")
                .param("departamento", "15").param("provincia", "1501").param("ubigeoId", distrito.toString())
                .param("latitud", "-12.046374").param("longitud", "-77.042793"))
                .andExpect(status().is3xxRedirection());
        var estacion = estacionRepo.findByCodigo("EI-LIM").orElseThrow();
        String ruta = "/estaciones/" + estacion.getId();
        mvc.perform(get("/estaciones").param("q", "EI-LIM"))
                .andExpect(status().isOk()).andExpect(content().string(containsString("EI-LIM")));
        mvc.perform(get(ruta + "/editar")).andExpect(status().isOk());
        mvc.perform(get(ruta + "/estado")).andExpect(status().isOk());
        mvc.perform(post("/catalogos/ubigeos/" + distrito + "/estado").with(csrf()))
                .andExpect(status().is3xxRedirection());
        assertThat(ubigeos.findById(distrito).orElseThrow().isActivo()).isTrue();

        var form = valido();
        mvc.perform(post("/sismos/nuevo").with(user("admin").roles("ADMIN")).with(csrf())
                .param("codigo", form.getCodigo())
                .param("fechaHora", form.getFechaHora().format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm")))
                .param("magnitud", form.getMagnitud().toPlainString()).param("profundidadKm", form.getProfundidadKm().toPlainString())
                .param("referencia", form.getReferencia()).param("ubigeoId", distrito.toString())
                .param("departamento", "15").param("provincia", "1501")
                .param("tipoAlertaId", form.getTipoAlertaId().toString()).param("estacionId", estacion.getId().toString())
                .param("canal", form.getCanal()).param("estado", form.getEstado()))
                .andExpect(status().is3xxRedirection());
        var evento = sismoRepo.findByCodigo(form.getCodigo()).orElseThrow();
        mvc.perform(post(ruta + "/estado").with(csrf()).param("estado", "INACTIVO"))
                .andExpect(redirectedUrl(ruta));
        assertThat(estacionRepo.findById(estacion.getId()).orElseThrow().getEstado()).isEqualTo(EstadoMaestro.INACTIVO);
        mvc.perform(get(ruta)).andExpect(status().isOk()).andExpect(content().string(containsString(evento.getCodigo())));
        mvc.perform(get("/sismos/" + evento.getId())).andExpect(status().isOk())
                .andExpect(content().string(containsString("EI-LIM")));
        mvc.perform(get(ruta + "/editar").with(user("operador").roles("OPERADOR"))).andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "admin", roles = "ADMIN")
    void seguimientoActualizaEstadoYConservaHistorialParaElLector() throws Exception {
        bases();
        var evento = sismos.guardar(null, valido());
        String detalle = "/sismos/" + evento.getId();
        String escribible = detalle + "/seguimiento";
        mvc.perform(post(escribible).with(user("lector").roles("LECTOR")).with(csrf())
                .param("estado", "VERIFICADO").param("nota", "Intento de solo lectura"))
                .andExpect(status().isForbidden());
        assertThat(sismos.obtener(evento.getId()).getEstado()).isEqualTo(EstadoSismo.PENDIENTE);
        mvc.perform(post(escribible).with(user("operador").roles("OPERADOR")).with(csrf())
                .param("estado", "EN_VERIFICACION").param("nota", "   "))
                .andExpect(status().isOk()).andExpect(model().attributeHasFieldErrors("seguimientoForm", "nota"));
        mvc.perform(post(escribible).with(user("operador").roles("OPERADOR")).with(csrf())
                .param("estado", "EN_VERIFICACION").param("nota", "Se contrastaron los datos con el reporte de campo."))
                .andExpect(redirectedUrl(detalle + "#seguimiento"));
        assertThat(sismos.obtener(evento.getId()).getEstado()).isEqualTo(EstadoSismo.EN_VERIFICACION);
        assertThat(seguimientoRepo.findBySismoIdOrderByFechaDescIdDesc(evento.getId())).hasSize(2)
                .first().satisfies(entrada -> {
                    assertThat(entrada.getEstadoAnterior()).isEqualTo(EstadoSismo.PENDIENTE);
                    assertThat(entrada.getAutor()).isEqualTo("operador");
                });
        mvc.perform(get(detalle).with(user("lector").roles("LECTOR"))).andExpect(status().isOk())
                .andExpect(content().string(containsString("Se contrastaron los datos con el reporte de campo.")))
                .andExpect(content().string(not(containsString("Registrar seguimiento"))));
    }
}
