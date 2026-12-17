package pe.isil.sismos.model;

public enum AccionBitacora {
    INICIO_SESION("Inicio de sesión", "exito"),
    SESION_FALLIDA("Inicio de sesión fallido", "alerta"),
    CIERRE_SESION("Cierre de sesión", "neutro"),
    ACCESO_DENEGADO("Acceso denegado", "peligro"),
    ALTA("Alta", "exito"),
    EDICION("Edición", "info"),
    BAJA("Baja lógica", "peligro"),
    RESTAURACION("Restauración", "info"),
    CAMBIO_ESTADO("Cambio de estado", "info"),
    IMPORTACION("Importación", "exito"),
    IMPORTACION_RECHAZADA("Importación rechazada", "alerta"),
    EXPORTACION("Exportación", "neutro");

    private final String etiqueta;
    private final String tono;

    AccionBitacora(String etiqueta, String tono) {
        this.etiqueta = etiqueta;
        this.tono = tono;
    }

    public String getEtiqueta() { return etiqueta; }
    public String getTono() { return tono; }

    @Override
    public String toString() { return etiqueta; }
}
