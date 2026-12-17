package pe.isil.sismos.web;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.data.domain.Page;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.util.UriComponentsBuilder;
import pe.isil.sismos.service.Validacion;

/**
 * Datos de navegación de una página de resultados. Construye los enlaces conservando
 * los filtros actuales para cambiar de página, de tamaño o de orden.
 */
public class Paginacion {
    private final Page<?> pagina;
    private final String ruta;
    private final MultiValueMap<String, String> parametros;
    private final String orden;
    private final String dir;

    private Paginacion(Page<?> pagina, String ruta, MultiValueMap<String, String> parametros, String orden, String dir) {
        this.pagina = pagina;
        this.ruta = ruta;
        this.parametros = parametros;
        this.orden = orden;
        this.dir = dir;
    }

    public static Paginacion de(Page<?> pagina, HttpServletRequest request, String orden, String dir) {
        MultiValueMap<String, String> params = new LinkedMultiValueMap<>();
        for (Map.Entry<String, String[]> e : request.getParameterMap().entrySet()) {
            for (String valor : e.getValue()) {
                if (valor != null && !valor.isBlank() && !e.getKey().startsWith("_")) {
                    params.add(e.getKey(), valor);
                }
            }
        }
        return new Paginacion(pagina, request.getRequestURI(), params, orden, dir);
    }

    public int getNumero() { return pagina.getNumber() + 1; }
    public int getTotalPaginas() { return Math.max(1, pagina.getTotalPages()); }
    public long getTotalElementos() { return pagina.getTotalElements(); }
    public int getTamano() { return pagina.getSize(); }
    public boolean isPrimera() { return pagina.isFirst(); }
    public boolean isUltima() { return pagina.isLast() || pagina.getTotalPages() == 0; }
    public long getDesde() { return pagina.getTotalElements() == 0 ? 0 : (long) pagina.getNumber() * pagina.getSize() + 1; }
    public long getHasta() { return (long) pagina.getNumber() * pagina.getSize() + pagina.getNumberOfElements(); }
    public List<Integer> getTamanos() { return Validacion.TAMANOS_PAGINA; }
    public String getOrden() { return orden; }
    public String getDir() { return dir; }

    /** Números de página visibles; 0 representa un salto («…»). */
    public List<Integer> getPaginas() {
        int total = getTotalPaginas();
        int actual = getNumero();
        List<Integer> lista = new ArrayList<>();
        for (int i = 1; i <= total; i++) {
            if (i == 1 || i == total || Math.abs(i - actual) <= 2) {
                lista.add(i);
            } else if (!lista.isEmpty() && lista.getLast() != 0) {
                lista.add(0);
            }
        }
        return lista;
    }

    /** Enlace a una página (numerada desde 1). */
    public String url(int numero) {
        return construir(Map.of("page", String.valueOf(Math.max(0, numero - 1))));
    }

    public String urlTamano(int tamano) {
        return construir(Map.of("size", String.valueOf(tamano), "page", "0"));
    }

    /** Alterna asc/desc si se pulsa la misma columna; una columna nueva empieza con su orden natural. */
    public String urlOrden(String campo) {
        String nuevaDir;
        if (campo.equals(orden)) {
            nuevaDir = "asc".equals(dir) ? "desc" : "asc";
        } else {
            nuevaDir = List.of("fecha", "magnitud", "profundidad", "registro", "alerta").contains(campo) ? "desc" : "asc";
        }
        return construir(Map.of("orden", campo, "dir", nuevaDir, "page", "0"));
    }

    /** Valor para aria-sort de la cabecera. */
    public String ariaSort(String campo) {
        if (!campo.equals(orden)) {
            return "none";
        }
        return "asc".equals(dir) ? "ascending" : "descending";
    }

    public String flecha(String campo) {
        if (!campo.equals(orden)) {
            return "↕";
        }
        return "asc".equals(dir) ? "↑" : "↓";
    }

    private String construir(Map<String, String> cambios) {
        MultiValueMap<String, String> p = new LinkedMultiValueMap<>(parametros);
        cambios.forEach((k, v) -> p.put(k, List.of(v)));
        return UriComponentsBuilder.fromPath(ruta).queryParams(p).encode().build().toUriString();
    }
}
