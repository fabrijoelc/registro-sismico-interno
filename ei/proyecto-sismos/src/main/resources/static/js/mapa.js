document.addEventListener('DOMContentLoaded', () => {
  const panel = document.querySelector('[data-mapa]');
  if (!panel) return;

  const avisoMapa = panel.querySelector('[data-mapa-aviso]');
  const botonConsulta = panel.querySelector('[data-consultar-usgs]');
  if (!window.L) {
    avisoMapa.textContent = 'No se pudo iniciar el mapa. Los detalles siguen disponibles en la lista de reportes.';
    avisoMapa.hidden = false;
    botonConsulta.disabled = true;
    return;
  }

  const L = window.L;
  const zonaPeru = [[-20, -84], [1, -67]];
  const mapa = L.map('mapa-sismos', { minZoom: 3, maxZoom: 11, scrollWheelZoom: false, preferCanvas: true });
  const local = L.layerGroup().addTo(mapa);
  const externo = L.layerGroup().addTo(mapa);
  const capaEstaciones = L.layerGroup().addTo(mapa);
  const estadoUsgs = panel.querySelector('[data-estado-usgs]');
  const resultadosUsgs = panel.querySelector('[data-resultados-usgs]');
  const verExterno = panel.querySelector('[data-capa="usgs"]');
  const formatoMagnitud = new Intl.NumberFormat('es-PE', { maximumFractionDigits: 2 });
  const formatoFecha = new Intl.DateTimeFormat('es-PE', { dateStyle: 'medium', timeStyle: 'short', timeZone: 'America/Lima' });

  const volverAPeru = () => mapa.fitBounds(zonaPeru, { padding: [18, 18], animate: false });
  volverAPeru();
  mapa.attributionControl.setPrefix('Leaflet');
  mapa.attributionControl.addAttribution('Natural Earth · límites de referencia');
  panel.querySelector('[data-recentrar]').addEventListener('click', volverAPeru);
  L.control.scale({ imperial: false }).addTo(mapa);

  async function json(url) {
    const respuesta = await fetch(url, { headers: { Accept: 'application/json' } });
    if (!respuesta.ok) throw new Error('No se pudo cargar la información.');
    return respuesta.json();
  }

  json(panel.dataset.base).then(base => {
    L.geoJSON(base, {
      pane: 'tilePane',
      interactive: false,
      style: feature => ({
        color: feature.properties.codigo === 'PER' ? '#60898e' : '#aabbb3',
        fillColor: feature.properties.codigo === 'PER' ? '#c9ded0' : '#edf0df',
        fillOpacity: 1,
        weight: 1
      })
    }).addTo(mapa);
  }).catch(() => {
    avisoMapa.textContent = 'No se pudo cargar el fondo del mapa. Los marcadores conservan sus coordenadas.';
    avisoMapa.hidden = false;
  });

  function popup(titulo, detalle, fecha, enlace) {
    const contenido = document.createElement('div');
    const codigo = document.createElement('strong');
    codigo.className = 'mapa-popup-codigo';
    codigo.textContent = titulo;
    const texto = document.createElement('span');
    texto.className = 'mapa-popup-detalle';
    texto.textContent = detalle;
    contenido.append(codigo, texto);
    if (fecha) {
      const momento = document.createElement('span');
      momento.className = 'mapa-popup-fecha';
      momento.textContent = formatoFecha.format(new Date(fecha)) + ' (Lima)';
      contenido.append(momento);
    }
    if (enlace) contenido.append(enlace);
    return contenido;
  }

  function marcador(capa, coordenadas, magnitud, color, contenido) {
    const radio = Math.max(5, Math.min(14, 2.2 * magnitud));
    return L.circleMarker(coordenadas, {
      radius: radio, color: '#fff', weight: 1.5, fillColor: color, fillOpacity: 0.9
    }).bindPopup(contenido).addTo(capa);
  }

  function conectarControl(capa, control, punto) {
    control.hidden = false;
    control.addEventListener('click', () => {
      const casilla = panel.querySelector(`[data-capa="${capa}"]`);
      casilla.checked = true;
      mapa.addLayer(capa === 'local' ? local : externo);
      mapa.setView(punto.getLatLng(), Math.max(mapa.getZoom(), 7), { animate: false });
      punto.openPopup();
    });
  }

  // Estaciones de monitoreo activas: triángulos para distinguirlas de los eventos (círculos).
  let estaciones = [];
  try { estaciones = JSON.parse(panel.dataset.estaciones || '[]'); } catch (e) { estaciones = []; }
  const contexto = (panel.dataset.contexto || '/').replace(/\/$/, '');
  const iconoEstacion = L.divIcon({ className: 'mapa-estacion', html: '<span></span>', iconSize: [16, 14], iconAnchor: [8, 10] });
  estaciones.forEach(e => {
    const enlace = document.createElement('a');
    enlace.href = `${contexto}/estaciones/${e.id}`;
    enlace.textContent = 'Ver estación';
    const contenido = popup(`${e.codigo} · ${e.nombre}`, e.lugar, null, enlace);
    L.marker([e.latitud, e.longitud], { icon: iconoEstacion, title: e.nombre, keyboard: true })
      .bindPopup(contenido).addTo(capaEstaciones);
  });

  for (const nombre of ['local', 'usgs', 'estaciones']) {
    const capa = nombre === 'local' ? local : (nombre === 'usgs' ? externo : capaEstaciones);
    const casilla = panel.querySelector(`[data-capa="${nombre}"]`);
    casilla.addEventListener('change', () => {
      if (casilla.checked) mapa.addLayer(capa);
      else mapa.removeLayer(capa);
    });
  }

  panel.querySelectorAll('[data-punto-local]').forEach(fila => {
    const { latitud, longitud, magnitud } = fila.dataset;
    const enlace = fila.querySelector('a');
    const verDetalle = enlace.cloneNode(true);
    verDetalle.textContent = 'Ver detalle del reporte';
    const lugar = fila.querySelector('[data-lugar]').textContent;
    const contenido = popup(enlace.textContent, `${lugar} · Magnitud ${formatoMagnitud.format(magnitud)}`, null, verDetalle);
    const punto = marcador(local, [Number(latitud), Number(longitud)], Number(magnitud), '#0e5478', contenido);
    conectarControl('local', fila.querySelector('[data-ubicar]'), punto);
  });

  function eventoExterno(evento) {
    const titulo = evento.lugar;
    const magnitud = `M ${formatoMagnitud.format(evento.magnitud)}`;
    const profundidad = evento.profundidadKm == null ? '' : ` · ${formatoMagnitud.format(evento.profundidadKm)} km de profundidad`;
    let fuente = null;
    if (/^[a-zA-Z0-9]{1,64}$/.test(evento.id)) {
      fuente = document.createElement('a');
      fuente.href = `https://earthquake.usgs.gov/earthquakes/eventpage/${evento.id}/executive`;
      fuente.target = '_blank';
      fuente.rel = 'noopener noreferrer';
      fuente.textContent = 'Ver evento en USGS';
    }
    const contenido = popup(titulo, `${magnitud}${profundidad}`, evento.fecha, fuente);
    const punto = marcador(externo, [evento.latitud, evento.longitud], evento.magnitud, '#9c4b1b', contenido);
    const fila = document.createElement('li');
    const descripcion = document.createElement('div');
    const lugar = document.createElement('strong');
    lugar.textContent = titulo;
    const fecha = document.createElement('p');
    fecha.textContent = formatoFecha.format(new Date(evento.fecha));
    descripcion.append(lugar, fecha);
    const ubicar = document.createElement('button');
    ubicar.className = 'mapa-ubicar';
    ubicar.type = 'button';
    ubicar.textContent = magnitud;
    ubicar.setAttribute('aria-label', `Ubicar evento USGS ${titulo}, magnitud ${evento.magnitud}`);
    conectarControl('usgs', ubicar, punto);
    fila.append(descripcion, ubicar);
    return fila;
  }

  botonConsulta.addEventListener('click', async () => {
    botonConsulta.disabled = true;
    estadoUsgs.hidden = false;
    estadoUsgs.textContent = 'Consultando el catálogo USGS…';
    try {
      const respuesta = await json(panel.dataset.usgs);
      externo.clearLayers();
      resultadosUsgs.replaceChildren(...respuesta.eventos.map(eventoExterno));
      verExterno.disabled = respuesta.eventos.length === 0;
      if (respuesta.estado === 'NO_DISPONIBLE') {
        estadoUsgs.textContent = 'USGS no está disponible. Vuelve a intentar en unos momentos.';
        return;
      }
      const momento = formatoFecha.format(new Date(respuesta.consultadoEn));
      const resultado = respuesta.eventos.length ? `${respuesta.eventos.length} eventos de referencia.` : 'Sin eventos en esta consulta.';
      if (respuesta.estado === 'DESACTUALIZADO') {
        estadoUsgs.textContent = `USGS no responde. Última consulta disponible del ${momento}. ${resultado}`;
      } else {
        estadoUsgs.textContent = `Consulta USGS del ${momento} (Lima). ${resultado}`;
      }
    } catch (error) {
      estadoUsgs.textContent = 'No se pudo consultar USGS. Vuelve a intentar en unos momentos.';
    } finally {
      botonConsulta.disabled = false;
    }
  });
});
