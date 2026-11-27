package pe.isil.sismos;

import java.math.BigDecimal;
import java.nio.file.*;
import java.time.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import pe.isil.sismos.dto.*;
import pe.isil.sismos.model.*;
import pe.isil.sismos.service.*;
import static org.assertj.core.api.Assertions.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@WithMockUser(username="admin", roles="ADMIN")
class FlujosIntegradosTest extends SoportePruebas {

    @Test void ingestaOficialCompletaConserva1891CodigosTildesYNotas() throws Exception {
        var r = importaciones.importar("UBIGEO", "UBIGEOS_2022_1891_distritos.csv", Files.readAllBytes(Path.of("datos/UBIGEOS_2022_1891_distritos.csv")));
        assertThat(r.total()).isEqualTo(1891); assertThat(r.importados()).isEqualTo(1891); assertThat(r.getCobertura()).isEqualTo(100);
        assertThat(r.codificacion()).startsWith("Windows-1252"); assertThat(r.departamentos()).isEqualTo(25);
        assertThat(r.provincias()).isEqualTo(196); assertThat(r.notas()+r.blancos()).isEqualTo(20);
        assertThat(ubigeos.findByCodigo("010101")).isPresent();
        assertThat(ubigeos.findByCodigo("020101").orElseThrow().getDepartamento()).isEqualTo("ANCASH");
        assertThat(ubigeos.findByCodigo("021806").orElseThrow().getNombre()).isEqualTo("NEPEÑA");
        assertThat(ubigeos.findAll()).allSatisfy(u -> assertThat(u.getCodigo()).matches("\\d{6}"));
        assertThat(importacionRepo.count()).isOne();
    }
    @Test void reimportarOficialNoDuplicaNiReactiva() throws Exception {
        byte[] archivo = Files.readAllBytes(Path.of("datos/UBIGEOS_2022_1891_distritos.csv"));
        importaciones.importar("UBIGEO", "oficial.csv", archivo);
        var uno=ubigeos.findByCodigo("010101").orElseThrow(); catalogos.cambiarEstado("ubigeos",uno.getId());
        var r=importaciones.importar("UBIGEO","oficial.csv",archivo);
        assertThat(r.importados()).isZero(); assertThat(r.omitidos()).isEqualTo(1891); assertThat(ubigeos.count()).isEqualTo(1891);
        assertThat(ubigeos.findById(uno.getId()).orElseThrow().isActivo()).isFalse();
    }
    @Test void filaInvalidaRevierteArchivoCompleto() {
        assertThatThrownBy(() -> importar("UBIGEO", CABECERA+"150101;LIMA;LIMA;LIMA;LIMA;1;COSTA\n02;ÁNCASH;HUARAZ;HUARAZ;HUARAZ;2;SIERRA\n")).isInstanceOf(ImportacionException.class);
        assertThat(ubigeos.count()).isZero(); assertThat(importacionRepo.count()).isZero();
        assertThat(bitacoraRepo.countByAccion(AccionBitacora.IMPORTACION_RECHAZADA)).isOne();
    }
    @Test void duplicadoDentroDeCsvCancelaTodo() {
        String fila="150101;LIMA;LIMA;LIMA;LIMA;1;COSTA\n";
        assertThatThrownBy(() -> importar("UBIGEO",CABECERA+fila+fila)).isInstanceOf(ImportacionException.class); assertThat(ubigeos.count()).isZero();
    }
    @Test void conflictoConBaseNoSobrescribeNiInsertaOtros() throws Exception {
        bases(); long antes=ubigeos.count();
        assertThatThrownBy(() -> importar("UBIGEO",CABECERA+"150102;LIMA;LIMA;ANCÓN;ANCÓN;1;COSTA\n150101;LIMA;LIMA;OTRO;OTRO;1;COSTA\n")).isInstanceOf(ImportacionException.class);
        assertThat(ubigeos.count()).isEqualTo(antes); assertThat(ubigeos.findByCodigo("150101").orElseThrow().getNombre()).isEqualTo("LIMA");
    }
    @Test void csvUtf8BomComillasYSaltosSeConservan() {
        importar("ALERTA","\uFEFFcodigo,nombre,color,prioridad,descripcion,estado\nQ,\"Aviso, interno\",VERDE,1,\"Línea 1\nLínea 2 con \"\"comillas\"\"\",ACTIVO\n");
        assertThat(alertas.findByCodigo("Q").orElseThrow().getDescripcion()).contains("Línea 1\nLínea 2","\"comillas\"");
    }
    @Test void csvCabeceraEquivocadaNoImporta() { assertThatThrownBy(() -> importar("UBIGEO","codigo,nombre,estado\n01,Lima,ACTIVO\n")).isInstanceOf(ImportacionException.class); assertThat(ubigeos.count()).isZero(); }
    @Test void csvCantidadColumnasIncorrectaNoImporta() { assertThatThrownBy(() -> importar("UBIGEO",CABECERA+"150101;LIMA;LIMA\n")).isInstanceOf(ImportacionException.class); }
    @Test void csvVacioNoImporta() { assertThatThrownBy(() -> importar("UBIGEO",CABECERA)).isInstanceOf(ImportacionException.class); }
    @Test void nombreDistritoObligatorio() { assertThatThrownBy(() -> importar("UBIGEO",CABECERA+"150101;LIMA;LIMA;;LIMA;1;COSTA\n")).isInstanceOf(ImportacionException.class); }
    @Test void regionNaturalDebeCoincidirConSuCodigo() { assertThatThrownBy(() -> importar("UBIGEO",CABECERA+"150101;LIMA;LIMA;LIMA;LIMA;1;SIERRA\n")).isInstanceOf(ImportacionException.class); }
    @ParameterizedTest @ValueSource(strings={"0","-1","2.5","x"}) void prioridadDebeSerEnteraPositiva(String p) {
        assertThatThrownBy(() -> importar("ALERTA","codigo,nombre,color,prioridad,descripcion,estado\nA,Aviso,VERDE,"+p+",Texto,ACTIVO\n")).isInstanceOf(ImportacionException.class); assertThat(alertas.count()).isZero();
    }
    @Test void sismoDanoPersistenciaYConsultaAsociada() throws Exception {
        bases(); var s=sismos.guardar(null,valido()); danos.registrar(s.getId(),danoValido());
        assertThat(sismos.obtener(s.getId()).getUbigeo().getCodigo()).isEqualTo("150101");
        assertThat(danos.listar(s.getId())).hasSize(1).allSatisfy(d->{assertThat(d.getTipoDano().getNombre()).isEqualTo("Vivienda"); assertThat(d.getCantidadAfectada()).isEqualTo(3); assertThat(d.getRegistradoPor()).isEqualTo("admin");});
    }
    @Test void edicionPersisteMismoIdYBitacora() throws Exception {
        bases(); var s=sismos.guardar(null,valido()); var f=sismos.formulario(s); f.setReferencia("Referencia corregida"); f.setEstado("EN_VERIFICACION"); sismos.guardar(s.getId(),f);
        assertThat(sismos.obtener(s.getId()).getReferencia()).isEqualTo("Referencia corregida"); assertThat(sismoRepo.count()).isOne(); assertThat(bitacoraRepo.countByAccion(AccionBitacora.EDICION)).isOne();
    }
    @Test void bajaLogicaConservaDatosYReservaCodigo() throws Exception {
        bases(); var s=sismos.guardar(null,valido()); sismos.darBaja(s.getId());
        assertThat(sismoRepo.findById(s.getId()).orElseThrow().isActivo()).isFalse(); assertThat(sismos.buscar(new FiltroSismos()).getTotalElements()).isZero();
        assertThatThrownBy(() -> sismos.guardar(null,valido())).isInstanceOf(ReglaNegocioException.class);
    }
    @Test void bajaConDanosBloqueada() throws Exception { bases(); var s=sismos.guardar(null,valido()); danos.registrar(s.getId(),danoValido()); assertThatThrownBy(()->sismos.darBaja(s.getId())).isInstanceOf(ReglaNegocioException.class); assertThat(sismos.obtener(s.getId()).isActivo()).isTrue(); }
    @Test void restauracionConMaestrosInactivosNoSePermite() throws Exception {
        bases(); var s=sismos.guardar(null,valido()); sismos.darBaja(s.getId()); catalogos.cambiarEstado("ubigeos",s.getUbigeo().getId());
        assertThatThrownBy(()->sismos.restaurar(s.getId())).isInstanceOf(ReglaNegocioException.class); assertThat(sismoRepo.findById(s.getId()).orElseThrow().isActivo()).isFalse();
    }
    @Test void restauracionNormalMantieneIdentidad() throws Exception { bases(); var s=sismos.guardar(null,valido()); sismos.darBaja(s.getId()); assertThat(sismos.restaurar(s.getId()).getId()).isEqualTo(s.getId()); assertThat(sismoRepo.count()).isOne(); }
    @Test void filtrosCodigoEstadoCombinados() throws Exception {
        bases(); sismos.guardar(null,valido()); var f=new FiltroSismos(); f.setQ("test"); f.setEstado("PENDIENTE"); assertThat(sismos.buscar(f).getTotalElements()).isOne(); f.setEstado("VERIFICADO"); assertThat(sismos.buscar(f).getTotalElements()).isZero();
    }
    @Test void noPermiteUbigeoInactivo() throws Exception { bases(); catalogos.cambiarEstado("ubigeos",valido().getUbigeoId()); assertThatThrownBy(()->sismos.guardar(null,valido())).isInstanceOf(ReglaNegocioException.class); assertThat(sismoRepo.count()).isZero(); }
    @Test void noPermiteAlertaInactiva() throws Exception { bases(); catalogos.cambiarEstado("alertas",valido().getTipoAlertaId()); assertThatThrownBy(()->sismos.guardar(null,valido())).isInstanceOf(ReglaNegocioException.class); }
    @Test void noPermiteTipoDanoInactivo() throws Exception { bases(); var s=sismos.guardar(null,valido()); catalogos.cambiarEstado("danos",danoValido().getTipoDanoId()); assertThatThrownBy(()->danos.registrar(s.getId(),danoValido())).isInstanceOf(ReglaNegocioException.class); assertThat(danoRepo.count()).isZero(); }
    @Test void noPermiteDanoEnSismoDeBaja() throws Exception { bases(); var s=sismos.guardar(null,valido()); sismos.darBaja(s.getId()); assertThatThrownBy(()->danos.registrar(s.getId(),danoValido())).isInstanceOf(NoEncontradoException.class); }
    @Test void maestrosAsociadosNoPuedenDesactivarse() throws Exception {
        bases(); var s=sismos.guardar(null,valido()); danos.registrar(s.getId(),danoValido());
        assertThatThrownBy(()->catalogos.cambiarEstado("ubigeos",s.getUbigeo().getId())).isInstanceOf(ReglaNegocioException.class);
        assertThatThrownBy(()->catalogos.cambiarEstado("alertas",s.getTipoAlerta().getId())).isInstanceOf(ReglaNegocioException.class);
        assertThatThrownBy(()->catalogos.cambiarEstado("danos",danoValido().getTipoDanoId())).isInstanceOf(ReglaNegocioException.class);
    }
    @ParameterizedTest @ValueSource(strings={"-0.1","10.1","4.555"}) void magnitudValidadaTambienEnServicio(String m) throws Exception { bases(); var f=valido(); f.setMagnitud(new BigDecimal(m)); assertThatThrownBy(()->sismos.guardar(null,f)).isInstanceOf(ReglaNegocioException.class); assertThat(sismoRepo.count()).isZero(); }
    @Test void fechaFuturaRechazada() throws Exception { bases(); var f=valido(); f.setFechaHora(LocalDateTime.now().plusDays(2)); assertThatThrownBy(()->sismos.guardar(null,f)).isInstanceOf(ReglaNegocioException.class); }
    @Test void fechaAnterior1900Rechazada() throws Exception { bases(); var f=valido(); f.setFechaHora(LocalDateTime.of(1899,1,1,0,0)); assertThatThrownBy(()->sismos.guardar(null,f)).isInstanceOf(ReglaNegocioException.class); }
    @Test void coordenadasDebenIngresarseJuntas() throws Exception { bases(); var f=valido(); f.setLatitud(new BigDecimal("-12.04")); assertThatThrownBy(()->sismos.guardar(null,f)).isInstanceOf(ReglaNegocioException.class); }
    @Test void cantidadCeroNoGuardaDano() throws Exception { bases(); var s=sismos.guardar(null,valido()); var f=danoValido(); f.setCantidadAfectada(0); assertThatThrownBy(()->danos.registrar(s.getId(),f)).isInstanceOf(ReglaNegocioException.class); assertThat(danoRepo.count()).isZero(); }
    @Test void paginacionOrdenYTamanoConfigurablesSobre1891() throws Exception {
        importaciones.importar("UBIGEO","oficial.csv",Files.readAllBytes(Path.of("datos/UBIGEOS_2022_1891_distritos.csv")));
        var f=new FiltroUbigeos(); f.setSize(25); var primera=ubicaciones.buscar(f); f.setPage(1); var segunda=ubicaciones.buscar(f);
        assertThat(primera.getContent()).hasSize(25); assertThat(primera.getTotalPages()).isEqualTo(76); assertThat(segunda.getContent()).hasSize(25);
        assertThat(primera.getContent()).extracting(Ubigeo::getCodigo).doesNotContainAnyElementsOf(segunda.getContent().stream().map(Ubigeo::getCodigo).toList());
        f.setPage(0); f.setSize(100); f.setDir("desc"); var cien=ubicaciones.buscar(f); assertThat(cien.getContent()).hasSize(100); assertThat(cien.getContent().getFirst().getCodigo()).isGreaterThan(cien.getContent().getLast().getCodigo());
    }
    @Test void dashboardCalculosRealesYFiltrosCoinciden() throws Exception {
        bases(); var a=valido(); a.setFechaHora(LocalDateTime.now(ZoneId.of("America/Lima")).minusDays(2)); var s=sismos.guardar(null,a); danos.registrar(s.getId(),danoValido());
        var b=valido(); b.setCodigo("SIS-TEST-002"); b.setUbigeoId(ubigeos.findByCodigo("020101").orElseThrow().getId()); b.setEstado("VERIFICADO"); b.setMagnitud(new BigDecimal("6.2")); sismos.guardar(null,b);
        var f=new FiltroPanel(); f.setPeriodo("30d"); var p=dashboard.calcular(f); assertThat(p.getTotal()).isEqualTo(2); assertThat(p.getTotalReportesDano()).isOne(); assertThat(p.getTotalAtrasados()).isOne();
        assertThat(p.getIndicadores()).hasSizeGreaterThanOrEqualTo(4); assertThat(p.getSerie().stream().mapToLong(Panel.Punto::valor).sum()).isEqualTo(2); assertThat(p.getDepartamentos()).hasSize(2);
        assertThat(p.getIndicadores().stream().filter(k->k.clave().equals("verificacion")).findFirst().orElseThrow().valor()).isEqualTo("50");
        f.setDep("15"); var lima=dashboard.calcular(f); assertThat(lima.getTotal()).isOne(); assertThat(lima.getTotalReportesDano()).isOne();
    }
    @Test void paginaFueraDeRangoYTamanoNoPermitidoSeCorrigen() throws Exception {
        bases(); var f=new FiltroUbigeos(); f.setPage(999); f.setSize(17);
        var p=ubicaciones.buscar(f); assertThat(p.getNumber()).isZero(); assertThat(p.getSize()).isEqualTo(25); assertThat(p.getContent()).hasSize(3);
        f.setQ("sin coincidencias"); f.setPage(999); var vacia=ubicaciones.buscar(f); assertThat(vacia.getNumber()).isZero(); assertThat(vacia.getTotalElements()).isZero();
    }
    @Test void dashboardVacioNoInventaDatos() { var p=dashboard.calcular(new FiltroPanel()); assertThat(p.getTotal()).isZero(); assertThat(p.getIndicadores().stream().filter(k->k.clave().equals("registrados")).findFirst().orElseThrow().valor()).isEqualTo("0"); assertThat(p.getSerie()).allSatisfy(x->assertThat(x.valor()).isZero()); }
    @Test void csvSismoConMismoCodigoPeroReferenciaDistintaSeRechaza() throws Exception {
        bases(); String cab="codigo,fecha_hora,magnitud,profundidad_km,referencia,ubigeo,tipo_alerta,canal,estado,latitud,longitud,observaciones\n";
        String fila="CSV-001,2026-10-15 10:00,4.5,30,Referencia original,150101,INFO,LLAMADA,PENDIENTE,,,\n";
        importar("SISMO",cab+fila); assertThatThrownBy(()->importar("SISMO",cab+fila.replace("Referencia original","Otra referencia"))).isInstanceOf(ImportacionException.class); assertThat(sismoRepo.count()).isOne();
    }
    @Test void passwordEncoderYUnicoAdminProtegidos() {
        var u=usuarios.crear(usuario("lectura1","LECTOR")); assertThat(u.getRol()).isEqualTo(RolUsuario.LECTOR); assertThat(u.getPasswordHash()).startsWith("$2").isNotEqualTo("Clave#2026Pruebas");
        assertThatThrownBy(()->usuarios.crear(usuario("admin2","ADMIN"))).isInstanceOf(ReglaNegocioException.class);
        assertThatThrownBy(()->usuarios.cambiarEstado(usuarioRepo.findByUsernameIgnoreCase("admin").orElseThrow().getId())).isInstanceOf(ReglaNegocioException.class);
        assertThat(usuarioRepo.countByRol(RolUsuario.ADMIN)).isOne();
    }
    @Test void bcryptRechazaMasDe72BytesSinError500() { var f=usuario("pruebabytes","LECTOR"); String clave="ñ".repeat(40)+"A1"; f.setPassword(clave);f.setConfirmacion(clave);assertThatThrownBy(()->usuarios.crear(f)).isInstanceOf(ReglaNegocioException.class).hasMessageContaining("72 bytes"); }
    @Test void baseImpideSegundoAdministradorAunqueSeOmitaServicio() {
        Usuario otro=new Usuario(); otro.setUsername("adminexterno");otro.setNombre("No permitido");otro.setPasswordHash("hash-de-prueba");otro.setRol(RolUsuario.ADMIN);otro.setFechaCreacion(LocalDateTime.now());
        assertThatThrownBy(()->usuarioRepo.saveAndFlush(otro)).isInstanceOf(DataIntegrityViolationException.class); assertThat(usuarioRepo.countByRol(RolUsuario.ADMIN)).isOne();
    }
}
