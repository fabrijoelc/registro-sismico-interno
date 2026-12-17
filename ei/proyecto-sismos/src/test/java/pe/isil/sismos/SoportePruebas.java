package pe.isil.sismos;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.ZoneId;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import pe.isil.sismos.dto.*;
import pe.isil.sismos.repository.*;
import pe.isil.sismos.service.*;

/** Datos sintéticos y pequeños para los flujos; la prueba de ingesta usa el CSV oficial completo. */
abstract class SoportePruebas {
    static final String CABECERA = "IDDIST;NOMBDEP;NOMBPROV;NOMBDIST;NOM_CAPITAL (LEGAL);COD_ REG_NAT;REGION NATURAL\n";
    @Autowired ImportacionService importaciones;
    @Autowired CatalogoService catalogos;
    @Autowired SismoService sismos;
    @Autowired ReporteDanoService danos;
    @Autowired UbigeoService ubicaciones;
    @Autowired DashboardService dashboard;
    @Autowired UsuarioService usuarios;
    @Autowired UbigeoRepository ubigeos;
    @Autowired TipoAlertaRepository alertas;
    @Autowired TipoDanoRepository tipos;
    @Autowired SismoRepository sismoRepo;
    @Autowired EstacionRepository estacionRepo;
    @Autowired SeguimientoSismoRepository seguimientoRepo;
    @Autowired ReporteDanoRepository danoRepo;
    @Autowired BitacoraRepository bitacoraRepo;
    @Autowired ImportacionRepository importacionRepo;
    @Autowired UsuarioRepository usuarioRepo;

    @BeforeEach void limpiarDatosDeCadaCaso() {
        seguimientoRepo.deleteAllInBatch();
        danoRepo.deleteAllInBatch(); sismoRepo.deleteAllInBatch(); estacionRepo.deleteAllInBatch(); tipos.deleteAllInBatch();
        alertas.deleteAllInBatch(); ubigeos.deleteAllInBatch(); importacionRepo.deleteAllInBatch(); bitacoraRepo.deleteAllInBatch();
        usuarioRepo.findAll().stream().filter(u -> !java.util.Set.of("admin", "operador", "lector").contains(u.getUsername())).forEach(usuarioRepo::delete);
    }

    byte[] bytes(String texto) { return texto.getBytes(StandardCharsets.UTF_8); }
    ResultadoImportacion importar(String tipo, String contenido) { return importaciones.importar(tipo, "prueba.csv", bytes(contenido)); }
    void bases() throws Exception {
        importar("UBIGEO", CABECERA + "150101;LIMA;LIMA;LIMA;LIMA;1;COSTA\n020101;ÁNCASH;HUARAZ;HUARAZ;HUARAZ;2;SIERRA\n010101;AMAZONAS;CHACHAPOYAS;CHACHAPOYAS;CHACHAPOYAS;3;SELVA ALTA\n");
        importaciones.importar("ALERTA", "tipo_alerta.csv", Files.readAllBytes(Path.of("datos/tipo_alerta.csv")));
        importaciones.importar("DANO", "tipo_dano.csv", Files.readAllBytes(Path.of("datos/tipo_dano.csv")));
    }
    SismoForm valido() {
        SismoForm f = new SismoForm(); f.setCodigo("SIS-TEST-001");
        f.setFechaHora(LocalDateTime.now(ZoneId.of("America/Lima")).minusHours(2).withNano(0));
        f.setMagnitud(new BigDecimal("4.55")); f.setProfundidadKm(new BigDecimal("35.50"));
        f.setReferencia("A 15 km al sur de Lima");
        f.setUbigeoId(ubigeos.findByCodigo("150101").orElseThrow().getId());
        f.setDepartamento("15"); f.setProvincia("1501");
        f.setTipoAlertaId(alertas.findByCodigo("INFO").orElseThrow().getId());
        f.setCanal("LLAMADA"); f.setEstado("PENDIENTE"); return f;
    }
    ReporteDanoForm danoValido() {
        ReporteDanoForm f = new ReporteDanoForm(); f.setTipoDanoId(tipos.findByCodigo("DAN-02").orElseThrow().getId());
        f.setCantidadAfectada(3); f.setDescripcion("Tres viviendas de demostración con fisuras."); return f;
    }
    UsuarioForm usuario(String username, String rol) {
        UsuarioForm f = new UsuarioForm(); f.setUsername(username); f.setNombre("Persona de prueba"); f.setRol(rol);
        f.setPassword("Clave#2026Pruebas"); f.setConfirmacion("Clave#2026Pruebas"); return f;
    }
}
