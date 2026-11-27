package pe.isil.sismos.web;

/** CSVPrinter escapa comas/comillas; este paso evita fórmulas al abrir textos libres en Excel. */
final class CsvSeguro {
    private CsvSeguro() { }
    static String texto(String valor) {
        if (valor == null || valor.isEmpty()) return valor;
        String inicio = valor.stripLeading();
        if ((!inicio.isEmpty() && "=+-@".indexOf(inicio.charAt(0)) >= 0)
                || Character.isISOControl(valor.charAt(0))) return "'" + valor;
        return valor;
    }
}
