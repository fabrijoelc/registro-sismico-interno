# Mapa sísmico y catálogo USGS

En el menú **Mapa** se muestran los reportes activos con ambas coordenadas, con un límite de 200 puntos recientes por filtro. Cada punto lleva al detalle del reporte. Fechas y departamento filtran los datos del sistema. Los reportes sin coordenadas siguen apareciendo en el listado general.

Las **estaciones activas** se dibujan como triángulos verdes en su propia capa (casilla «Estaciones») y abren su ficha. El tamaño de cada círculo crece con la magnitud; la leyenda bajo el mapa explica tamaños y colores.

**Consultar USGS** solicita a Spring el catálogo público externo de referencia. El servidor llama al catálogo USGS FDSN y lee GeoJSON. La consulta de los últimos 30 días cubre la caja de latitudes -20 a 1 y longitudes -84 a -67, con magnitud mínima 3.5 y un máximo de 100 eventos recientes. Esta caja incluye Perú y zonas cercanas. La capa externa tiene su propia leyenda, listado y fecha de consulta. Los eventos externos no se guardan como reportes ni cambian los gráficos internos.

El servidor comparte una consulta durante diez minutos. Si el proveedor falla, intenta nuevamente después de treinta segundos y muestra, cuando existe, la última respuesta con una antigüedad inferior a 24 horas. Sin datos de respaldo muestra un aviso de indisponibilidad. La capa interna funciona con una base geográfica local.

## Fuentes y licencias

- U.S. Geological Survey. (s. f.). *API documentation: Earthquake Catalog*. https://earthquake.usgs.gov/fdsnws/event/1/
- U.S. Geological Survey. (s. f.). *GeoJSON summary format*. https://earthquake.usgs.gov/earthquakes/feed/v1.0/geojson.php
- Natural Earth. (s. f.). *Admin 0 - Countries*. Base de referencia para Sudamérica, escala 1:110 m, versión 5.1.2. https://www.naturalearthdata.com/downloads/110m-cultural-vectors/110m-admin-0-countries/
- Natural Earth. (s. f.). *Terms of use*. Capas cartográficas de dominio público. https://www.naturalearthdata.com/about/terms-of-use/
- Leaflet. (s. f.). *Leaflet API reference 1.9.4*. Distribución BSD-2-Clause incluida en `src/main/resources/static/js/vendor/leaflet/`. https://leafletjs.com/reference-1.9.4.html
