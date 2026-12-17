package pe.isil.sismos;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.format.DateTimeFormatter;
import pe.isil.sismos.dto.CatalogoForm;
import pe.isil.sismos.dto.SismoForm;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import static org.assertj.core.api.Assertions.*;
import static org.hamcrest.Matchers.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class WebFlujosTest extends SoportePruebas {
    @Autowired MockMvc mvc;

    private MockHttpServletRequestBuilder nuevo() {
        var f=valido();
        return post("/sismos/nuevo").with(csrf()).param("codigo",f.getCodigo())
                .param("fechaHora",f.getFechaHora().format(DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm")))
                .param("magnitud","4.55").param("profundidadKm","35.50").param("referencia",f.getReferencia())
                .param("departamento","15").param("provincia","1501").param("ubigeoId",f.getUbigeoId().toString())
                .param("tipoAlertaId",f.getTipoAlertaId().toString()).param("canal","LLAMADA").param("estado","PENDIENTE");
    }

    @Test void loginPublicoIncluyeFormularioYTokenCsrf() throws Exception {
        mvc.perform(get("/login")).andExpect(status().isOk()).andExpect(content().string(containsString("name=\"username\"")))
                .andExpect(content().string(containsString("type=\"password\""))).andExpect(content().string(containsString("_csrf")))
                .andExpect(content().string(containsString("Bienvenido al registro")))
                .andExpect(content().string(containsString("id=\"login-title\"")))
                .andExpect(content().string(containsString("data-password-toggle=\"password\"")))
                .andExpect(content().string(containsString("aria-label=\"Mostrar contraseña\"")))
                .andExpect(content().string(containsString("class=\"password-eye\"")))
                .andExpect(content().string(not(containsString("Cada reporte,"))))
                .andExpect(content().string(not(containsString("Información para actuar"))));
        mvc.perform(get("/login?error")).andExpect(status().isOk())
                .andExpect(content().string(containsString("Revisa tu usuario y contraseña.")));
        mvc.perform(get("/login?salida")).andExpect(status().isOk())
                .andExpect(content().string(containsString("Cerraste tu sesión correctamente.")));
        mvc.perform(get("/login?inactiva")).andExpect(status().isOk())
                .andExpect(content().string(containsString("La cuenta fue desactivada.")))
                .andExpect(content().string(containsString("_csrf")));
    }
    @Test void sinAutenticarRedirigeLoginEnTodosLosRecursosInternos() throws Exception {
        for(String ruta:new String[]{"/panel","/sismos","/catalogos/ubigeos","/importaciones","/usuarios","/api/ubigeos/provincias"})
            mvc.perform(get(ruta)).andExpect(status().is3xxRedirection()).andExpect(redirectedUrlPattern("**/login"));
    }
    @Test void loginRealCorrectoUsaUsuarioPersistidoYCifrado() throws Exception {
        mvc.perform(formLogin("/login").user("admin").password("Admin#Prueba2026"))
                .andExpect(status().is3xxRedirection()).andExpect(authenticated().withUsername("admin").withRoles("ADMIN"));
        assertThat(bitacoraRepo.countByAccion(pe.isil.sismos.model.AccionBitacora.INICIO_SESION)).isOne();
    }
    @Test void loginRealIncorrectoNoAutentica() throws Exception {
        mvc.perform(formLogin("/login").user("admin").password("incorrecta"))
                .andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/login?error")).andExpect(unauthenticated());
    }
    @Test void lectorNoPuedeEjecutarAccionesAdministrativas() throws Exception {
        mvc.perform(get("/importaciones").with(user("lector").roles("LECTOR"))).andExpect(status().isForbidden());
        mvc.perform(post("/catalogos/ubigeos/nuevo").with(user("lector").roles("LECTOR")).with(csrf()).param("codigo","999999")).andExpect(status().isForbidden());
        assertThat(ubigeos.count()).isZero();
    }
    @Test @WithMockUser(username="admin", roles="ADMIN")
    void lectorConsultaPeroNoRegistraNiVeFormulariosDeEscritura() throws Exception {
        bases(); mvc.perform(get("/sismos").with(user("lector").roles("LECTOR"))).andExpect(status().isOk());
        mvc.perform(get("/sismos/nuevo").with(user("lector").roles("LECTOR"))).andExpect(status().isForbidden());
        mvc.perform(nuevo().with(user("lector").roles("LECTOR"))).andExpect(status().isForbidden()); assertThat(sismoRepo.count()).isZero();
    }
    @Test @WithMockUser(username="admin", roles="ADMIN")
    void administradorAccedeAPantallasInternasCompletas() throws Exception {
        bases();
        for(String ruta:new String[]{"/panel","/sismos","/sismos/nuevo","/sismos/archivo","/catalogos/ubigeos","/catalogos/alertas","/catalogos/danos","/catalogos/ubigeos/nuevo","/catalogos/alertas/nuevo","/catalogos/danos/nuevo","/importaciones","/usuarios","/usuarios/nuevo","/bitacora"})
            mvc.perform(get(ruta)).andExpect(status().isOk());
    }
    @Test @WithMockUser(username="admin", roles="ADMIN")
    void csrfAusenteBloqueaCambios() throws Exception {
        mvc.perform(post("/catalogos/alertas/nuevo").param("codigo","FALLO").param("nombre","No guardar").param("color","VERDE").param("prioridad","1").param("estado","ACTIVO"))
                .andExpect(status().isForbidden()); assertThat(alertas.count()).isZero();
    }
    @Test @WithMockUser(username="admin", roles="ADMIN")
    void flujoCriticoAltaEdicionYConsultaSismo() throws Exception {
        bases(); mvc.perform(nuevo()).andExpect(status().is3xxRedirection()); Long id=sismoRepo.findByCodigo("SIS-TEST-001").orElseThrow().getId();
        mvc.perform(get("/sismos/"+id)).andExpect(status().isOk()).andExpect(content().string(containsString("SIS-TEST-001")));
        mvc.perform(get("/sismos/"+id+"/editar")).andExpect(status().isOk());
        mvc.perform(nuevo().with(request->{request.setRequestURI("/sismos/"+id+"/editar");request.setParameter("referencia","Referencia corregida en web");return request;})).andExpect(status().is3xxRedirection());
        assertThat(sismos.obtener(id).getReferencia()).isEqualTo("Referencia corregida en web");
    }
    @Test @WithMockUser(username="admin", roles="ADMIN")
    void flujoCriticoDanoAsociadoEscapaHtmlYRechazaCantidadCero() throws Exception {
        bases(); var s=sismos.guardar(null,valido()); String ruta="/sismos/"+s.getId()+"/danos/nuevo";
        mvc.perform(get(ruta)).andExpect(status().isOk());
        mvc.perform(post(ruta).with(csrf()).param("tipoDanoId",danoValido().getTipoDanoId().toString()).param("cantidadAfectada","0").param("descripcion","Tres viviendas"))
                .andExpect(status().isOk()).andExpect(model().attributeHasFieldErrors("form","cantidadAfectada")); assertThat(danoRepo.count()).isZero();
        mvc.perform(post(ruta).with(csrf()).param("tipoDanoId",danoValido().getTipoDanoId().toString()).param("cantidadAfectada","3").param("descripcion","<script>alert(1)</script> Tres viviendas de prueba"))
                .andExpect(status().is3xxRedirection());
        mvc.perform(get("/sismos/"+s.getId())).andExpect(status().isOk()).andExpect(content().string(containsString("&lt;script&gt;")))
                .andExpect(content().string(not(containsString("<script>alert(1)</script>")))); assertThat(danoRepo.count()).isOne();
    }
    @Test @WithMockUser(username="admin", roles="ADMIN")
    void flujoCriticoBajaYRestauracion() throws Exception {
        bases(); var s=sismos.guardar(null,valido());
        mvc.perform(get("/sismos/"+s.getId()+"/baja")).andExpect(status().isOk());
        mvc.perform(post("/sismos/"+s.getId()+"/baja").with(csrf())).andExpect(status().is3xxRedirection());
        mvc.perform(get("/sismos/"+s.getId())).andExpect(status().isNotFound());
        mvc.perform(get("/sismos/"+s.getId()+"/restaurar")).andExpect(status().isOk());
        mvc.perform(post("/sismos/"+s.getId()+"/restaurar").with(csrf())).andExpect(status().is3xxRedirection());
        mvc.perform(get("/sismos/"+s.getId())).andExpect(status().isOk());
    }
    @Test @WithMockUser(username="admin", roles="ADMIN")
    void validacionDeEntradaConservaFormulario() throws Exception {
        bases(); mvc.perform(nuevo().with(request->{request.setParameter("magnitud","11");return request;})).andExpect(status().isOk()).andExpect(model().attributeHasFieldErrors("form","magnitud")); assertThat(sismoRepo.count()).isZero();
    }
    @Test @WithMockUser(username="admin", roles="ADMIN")
    void importacionOficialWebCompletaYReimportacionIdempotente() throws Exception {
        var csv=new MockMultipartFile("archivo","UBIGEOS_2022_1891_distritos.csv","text/csv",Files.readAllBytes(Path.of("datos/UBIGEOS_2022_1891_distritos.csv")));
        mvc.perform(multipart("/importaciones").file(csv).param("tipo","UBIGEO").with(csrf())).andExpect(status().isOk()).andExpect(model().attributeExists("resultado")); assertThat(ubigeos.count()).isEqualTo(1891);
        mvc.perform(multipart("/importaciones").file(csv).param("tipo","UBIGEO").with(csrf())).andExpect(status().isOk()).andExpect(model().attributeExists("resultado")); assertThat(ubigeos.count()).isEqualTo(1891);
    }
    @Test @WithMockUser(username="admin", roles="ADMIN")
    void importacionInvalidaWebInformaFilaYRevierte() throws Exception {
        var csv=new MockMultipartFile("archivo","invalido.csv","text/csv",bytes(CABECERA+"150101;LIMA;LIMA;LIMA;LIMA;1;COSTA\n2;FALLA;FALLA;FALLA;FALLA;1;COSTA\n"));
        mvc.perform(multipart("/importaciones").file(csv).param("tipo","UBIGEO").with(csrf())).andExpect(status().isOk()).andExpect(model().attributeExists("errores")); assertThat(ubigeos.count()).isZero();
    }
    @Test @WithMockUser(username="admin", roles="ADMIN")
    void exportacionRespetaFiltrosYSeDescargaComoCsv() throws Exception {
        bases(); sismos.guardar(null,valido()); mvc.perform(get("/sismos/exportar").param("q","SIS-TEST"))
                .andExpect(status().isOk()).andExpect(header().string("Content-Disposition",containsString("attachment")))
                .andExpect(content().string(containsString("SIS-TEST-001")));
    }
    @Test @WithMockUser(username="lector", roles="LECTOR")
    void serviciosBloqueanEscrituraAunqueNoSeUseController() { assertThatThrownBy(()->catalogos.guardar("alertas",null,new CatalogoForm())).isInstanceOf(AccessDeniedException.class); assertThatThrownBy(()->sismos.guardar(null,new SismoForm())).isInstanceOf(AccessDeniedException.class); }
    @Test @WithMockUser(username="admin", roles="ADMIN")
    void cuentaDesactivadaNoPuedeIniciarSesion() throws Exception {
        var u=usuarios.crear(usuario("inactivo1","LECTOR")); usuarios.cambiarEstado(u.getId());
        org.springframework.security.test.context.TestSecurityContextHolder.clearContext();
        mvc.perform(formLogin("/login").user("inactivo1").password("Clave#2026Pruebas")).andExpect(unauthenticated()).andExpect(redirectedUrl("/login?error"));
    }
    @Test @WithMockUser(username="admin", roles="ADMIN")
    void desactivarCuentaRevocaSesionQueYaEstabaAbierta() throws Exception {
        var u=usuarios.crear(usuario("revocar1","OPERADOR"));
        org.springframework.security.test.context.TestSecurityContextHolder.clearContext();
        var login=mvc.perform(formLogin("/login").user("revocar1").password("Clave#2026Pruebas"))
                .andExpect(authenticated().withUsername("revocar1")).andReturn();
        var sesion=(org.springframework.mock.web.MockHttpSession)login.getRequest().getSession(false);
        var contexto=org.springframework.security.core.context.SecurityContextHolder.createEmptyContext();
        contexto.setAuthentication(new org.springframework.security.authentication.UsernamePasswordAuthenticationToken("admin","",
                java.util.List.of(new org.springframework.security.core.authority.SimpleGrantedAuthority("ROLE_ADMIN"))));
        org.springframework.security.core.context.SecurityContextHolder.setContext(contexto);
        usuarios.cambiarEstado(u.getId());
        org.springframework.security.test.context.TestSecurityContextHolder.clearContext();
        mvc.perform(get("/panel").session(sesion)).andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/login?inactiva")).andExpect(unauthenticated());
        assertThat(sesion.isInvalid()).isTrue();
    }
    @Test @WithMockUser(username="admin", roles="ADMIN")
    void csvNeutralizaFormulasTextualesSinConvertirNumerosNegativosEnTexto() throws Exception {
        bases();
        for(String prefijo:new String[]{"=","+","-","@"}) {
            var f=valido();f.setCodigo("CSV-SEGURO-"+sismoRepo.count());f.setReferencia(prefijo+"SUM(1,1)");
            f.setLatitud(new java.math.BigDecimal("-12.04"));f.setLongitud(new java.math.BigDecimal("-77.03"));sismos.guardar(null,f);
        }
        var respuesta=mvc.perform(get("/sismos/exportar")).andExpect(status().isOk()).andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        try(var parser=org.apache.commons.csv.CSVFormat.DEFAULT.builder().setDelimiter(';').build().parse(new java.io.StringReader(respuesta))) {
            var filas=parser.getRecords();assertThat(filas).hasSize(5);
            for(var fila:filas.subList(1,filas.size())) {
                assertThat(fila.get(6)).startsWith("'");
                assertThat(new java.math.BigDecimal(fila.get(12))).isEqualByComparingTo("-12.04");
                assertThat(new java.math.BigDecimal(fila.get(13))).isEqualByComparingTo("-77.03");
            }
        }
    }
}
