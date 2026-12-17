package pe.isil.sismos.service;

/**
 * Recibe el avance de una importación: filas de datos ya procesadas y total de filas del archivo.
 * El hilo de importación lo invoca; quien lo implementa debe ser seguro para lectura concurrente.
 */
@FunctionalInterface
public interface ProgresoImportacion {
    ProgresoImportacion NINGUNO = (procesadas, total) -> { };

    void avanzar(int procesadas, int total);
}
