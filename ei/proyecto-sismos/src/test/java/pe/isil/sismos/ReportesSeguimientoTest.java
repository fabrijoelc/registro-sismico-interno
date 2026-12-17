package pe.isil.sismos;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import pe.isil.sismos.dto.FiltroPanel;
import pe.isil.sismos.dto.Grafico;
import pe.isil.sismos.model.EstadoMaestro;
import pe.isil.sismos.service.ImportacionException;
import pe.isil.sismos.service.ReportesService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** EI: reportes gráficos (HU57, HU58), bandeja de seguimiento (HU17, HU60), estaciones por CSV (HU61) y avance (HU59). */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@WithMockUser(username = "admin", roles = "ADMIN")
class ReportesSeguimientoTest extends SoportePruebas {
    static final String ESTACIONES = "codigo,nombre,ubigeo,latitud,longitud,estado\n"
            + "EST-T-LIM,Estación Lima de prueba,150101,-12.046374,-77.042793,ACTIVO\n"
            + "EST-T-HUA,Estación Huaraz de prueba,020101,-9.530000,-77.528000,INACTIVO\n";
    static final String SISMOS = "codigo,fecha_hora,magnitud,profundidad_km,referencia,ubigeo,tipo_alerta,canal,estado,latitud,longitud,observaciones,estacion\n"
            + "SIS-T-01,2026-03-01 10:00,4.5,30,Prueba Lima 1,150101,PREV,LLAMADA,VERIFICADO,-12.1,-77.1,,EST-T-LIM\n"
            + "SIS-T-02,2026-03-02 11:00,3.2,120,Prueba Lima 2,150101,INFO,CORREO,PENDIENTE,,,,\n"
            + "SIS-T-03,2026-03-05 12:00,5.6,15,Prueba Huaraz,020101,ALER,MENSAJE,EN_VERIFICACION,-9.6,-77.6,,\n"
            + "SIS-T-04,2026-03-07 13:00,2.9,650,Prueba Amazonas,010101,INFO,LLAMADA,DESCARTADO,,,,\n";

    @Autowired MockMvc mvc;
    @Autowired ReportesService reportes;

    private void datos() throws Exception {
        bases();
        importar("ESTACION", ESTACIONES);
        importar("SISMO", SISMOS);
    }

    private FiltroPanel marzo() {
        FiltroPanel f = new FiltroPanel();
        f.setDesde(java.time.LocalDate.of(2026, 3, 1));
        f.setHasta(java.time.LocalDate.of(2026, 3, 31));
        return f;
    }

    @Test
    void importaEstacionesYVinculaLaEstacionDelHistorico() throws Exception {
        bases();
        var r = importar("ESTACION", ESTACIONES);
        assertThat(r.getImportados()).isEqualTo(2);
        assertThat(estacionRepo.findByCodigo("EST-T-HUA").orElseThrow().getEstado()).isEqualTo(EstadoMaestro.INACTIVO);
        assertThat(importar("ESTACION", ESTACIONES).getImportados()).isZero();
        assertThatThrownBy(() -> importar("ESTACION", "codigo,nombre,ubigeo,latitud,longitud,estado\n"
                + "EST-T-LIM,Otro nombre,150101,-12.046374,-77.042793,ACTIVO\n")).isInstanceOf(ImportacionException.class);

        importar("SISMO", SISMOS);
        assertThat(sismoRepo.findByCodigo("SIS-T-01").orElseThrow().getEstacion().getId())
                .isEqualTo(estacionRepo.findByCodigo("EST-T-LIM").orElseThrow().getId());
        assertThat(sismoRepo.findByCodigo("SIS-T-02").orElseThrow().getEstacion()).isNull();
        assertThatThrownBy(() -> importar("SISMO", SISMOS.lines().findFirst().orElseThrow() + "\n"
                + "SIS-T-09,2026-03-09 10:00,4.0,30,Estación inactiva,020101,INFO,LLAMADA,PENDIENTE,,,,EST-T-HUA\n"))
                .isInstanceOf(ImportacionException.class);
        assertThat(sismoRepo.findByCodigo("SIS-T-09")).isEmpty();
    }

    @Test
    void laImportacionInformaSuAvanceFilaPorFila() throws Exception {
        bases();
        importar("ESTACION", ESTACIONES);
        List<int[]> avance = new ArrayList<>();
        importaciones.importar("SISMO", "historico.csv", bytes(SISMOS), (hechas, total) -> avance.add(new int[]{hechas, total}));
        assertThat(avance).isNotEmpty();
        assertThat(avance).hasSize(4).allSatisfy(a -> assertThat(a[1]).isEqualTo(4));
        assertThat(avance.stream().mapToInt(a -> a[0]).toArray()).containsExactly(0, 1, 2, 3);
    }

    @Test
    void reportesGraficosCuadranConLosDatosRegistrados() throws Exception {
        datos();
        var r = reportes.calcular(marzo());
        assertThat(r.getTotal()).isEqualTo(4);
        Map<String, Grafico> graficos = r.getGraficos().stream().collect(Collectors.toMap(Grafico::clave, Function.identity()));
        assertThat(graficos).hasSize(11).containsKeys("evolucion", "estados", "departamentos", "magnitud", "profundidad",
                "alertas", "sectores", "estaciones", "canales", "dispersion", "actividad");
        for (String clave : List.of("estados", "departamentos", "magnitud", "profundidad", "alertas", "estaciones", "canales")) {
            assertThat(graficos.get(clave).getTotal()).as(clave).isEqualTo(4.0);
        }
        Grafico estados = graficos.get("estados");
        assertThat(estados.series().getFirst().valores()).containsExactly(1.0, 1.0, 1.0, 1.0);
        assertThat(graficos.get("departamentos").etiquetas()).containsExactly("LIMA", "AMAZONAS", "ÁNCASH");
        assertThat(graficos.get("profundidad").series().getFirst().valores()).containsExactly(2.0, 1.0, 1.0);
        assertThat(graficos.get("estaciones").etiquetas()).contains("Sin estación vinculada");
        assertThat(graficos.get("dispersion").series().getFirst().puntos()).hasSize(4);
        assertThat(graficos.get("actividad").getTotal()).isZero();

        FiltroPanel soloLima = marzo();
        soloLima.setDep("15");
        assertThat(reportes.calcular(soloLima).getTotal()).isEqualTo(2);
    }

    @Test
    void lasTresCuentasVenLosReportesYElCsvEsSeguro() throws Exception {
        datos();
        for (String rol : List.of("ADMIN", "OPERADOR", "LECTOR")) {
            mvc.perform(get("/reportes").param("desde", "2026-03-01").param("hasta", "2026-03-31")
                            .with(user(rol.toLowerCase()).roles(rol)))
                    .andExpect(status().isOk())
                    .andExpect(content().string(containsString("data-grafico")))
                    .andExpect(content().string(containsString("Magnitud frente a profundidad")))
                    .andExpect(content().string(containsString("chart.umd.js")));
        }
        byte[] csv = mvc.perform(get("/reportes/datos.csv").param("desde", "2026-03-01").param("hasta", "2026-03-31"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", containsString("attachment")))
                .andReturn().getResponse().getContentAsByteArray();
        String texto = new String(csv, StandardCharsets.UTF_8);
        assertThat(texto).startsWith("﻿grafico;categoria;serie;valor;desde;hasta;departamento;alerta");
        assertThat(texto).contains("Estado de revisión;Verificado;Sismos;1");
        assertThat(bitacoraRepo.findAll()).anyMatch(b -> "EXPORTACION".equals(b.getAccion().name()) && "GRAFICOS".equals(b.getReferencia()));
    }

    @Test
    void sinSesionLosReportesYLaBandejaPidenIngresar() throws Exception {
        mvc.perform(get("/reportes").with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.anonymous()))
                .andExpect(status().is3xxRedirection()).andExpect(redirectedUrlPattern("**/login"));
        mvc.perform(get("/seguimiento").with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.anonymous()))
                .andExpect(status().is3xxRedirection()).andExpect(redirectedUrlPattern("**/login"));
    }

    @Test
    void laBandejaMuestraSoloEventosAbiertosDelMasAntiguoAlMasReciente() throws Exception {
        datos();
        String pagina = mvc.perform(get("/seguimiento").with(user("lector").roles("LECTOR")))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String cola = pagina.substring(pagina.indexOf("titulo-cola"), pagina.indexOf("titulo-actividad"));
        assertThat(cola).contains("SIS-T-02", "SIS-T-03").doesNotContain("SIS-T-01", "SIS-T-04", ">Revisar<");
        assertThat(cola.indexOf("SIS-T-02")).isLessThan(cola.indexOf("SIS-T-03"));
        String verificacion = mvc.perform(get("/seguimiento").param("vista", "EN_VERIFICACION").with(user("operador").roles("OPERADOR")))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String colaVerificacion = verificacion.substring(verificacion.indexOf("titulo-cola"), verificacion.indexOf("titulo-actividad"));
        assertThat(colaVerificacion).contains("SIS-T-03", ">Revisar<").doesNotContain("SIS-T-02");
    }
}
