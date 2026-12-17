package pe.isil.sismos.model;

public enum TipoImportacion {
    UBIGEO("Ubigeos oficiales", "UBIGEOS_2022_1891_distritos.csv",
            "IDDIST;NOMBDEP;NOMBPROV;NOMBDIST;NOM_CAPITAL (LEGAL);COD_ REG_NAT;REGION NATURAL"),
    ALERTA("Tipos de alerta", "tipo_alerta.csv",
            "codigo,nombre,color,prioridad,descripcion,estado"),
    DANO("Tipos de daño", "tipo_dano.csv",
            "codigo,nombre,sector,descripcion,estado"),
    ESTACION("Estaciones de monitoreo", "demo/estaciones_demo.csv",
            "codigo,nombre,ubigeo,latitud,longitud,estado"),
    SISMO("Reportes sísmicos (histórico)", "demo/historico_sismos_2025_2026.csv",
            "codigo,fecha_hora,magnitud,profundidad_km,referencia,ubigeo,tipo_alerta,canal,estado,latitud,longitud,observaciones[,estacion]"),
    REPORTE_DANO("Reportes de daño", "demo/danos_demo.csv",
            "sismo,tipo_dano,cantidad_afectada,descripcion");

    private final String etiqueta;
    private final String archivoReferencia;
    private final String cabecera;

    TipoImportacion(String etiqueta, String archivoReferencia, String cabecera) {
        this.etiqueta = etiqueta;
        this.archivoReferencia = archivoReferencia;
        this.cabecera = cabecera;
    }

    public String getEtiqueta() { return etiqueta; }
    public String getArchivoReferencia() { return archivoReferencia; }
    public String getCabecera() { return cabecera; }

    @Override
    public String toString() { return etiqueta; }
}
