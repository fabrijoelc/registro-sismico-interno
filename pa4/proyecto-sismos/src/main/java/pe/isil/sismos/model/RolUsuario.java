package pe.isil.sismos.model;

/**
 * Roles de la PA4. Existe un único ADMIN; las cuentas OPERADOR registran y consultan,
 * pero no ejecutan acciones administrativas (importar, modificar catálogos, usuarios, bajas y bitácora).
 * LECTOR solo consulta información y no puede abrir formularios ni ejecutar escrituras.
 */
public enum RolUsuario {
    ADMIN("Administrador"),
    OPERADOR("Operador"),
    LECTOR("Lector");

    private final String etiqueta;

    RolUsuario(String etiqueta) { this.etiqueta = etiqueta; }

    public String getEtiqueta() { return etiqueta; }

    @Override
    public String toString() { return etiqueta; }
}
