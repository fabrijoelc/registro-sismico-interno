// Consulta el estado de una importación en segundo plano y actualiza la barra de progreso.
// El hilo de importación escribe el avance; esta página solo lo lee cada medio segundo.
const vistaImportacion = document.querySelector('[data-consulta-trabajo]');

if (vistaImportacion) {
  const encabezado = vistaImportacion.querySelector('#estado-carga');
  const aviso = vistaImportacion.querySelector('#consulta-aviso');
  const barra = vistaImportacion.querySelector('#progreso-barra');
  const texto = vistaImportacion.querySelector('#progreso-texto');
  const porcentaje = vistaImportacion.querySelector('#progreso-porcentaje');
  const tiempo = vistaImportacion.querySelector('#progreso-tiempo');
  const hilo = vistaImportacion.querySelector('#progreso-hilo');
  const formato = new Intl.NumberFormat('es-PE');

  function pintar(progreso) {
    vistaImportacion.dataset.estadoTrabajo = progreso.estado;
    encabezado.textContent = progreso.etiqueta;
    if (barra) barra.value = progreso.porcentaje;
    if (porcentaje) porcentaje.textContent = progreso.porcentaje + ' %';
    if (texto) {
      texto.textContent = progreso.total > 0
        ? `Fila ${formato.format(progreso.procesadas)} de ${formato.format(progreso.total)}`
        : (progreso.estado === 'EN_COLA' ? 'En cola: esperando el hilo de importación…' : 'Preparando el archivo…');
    }
    if (tiempo) tiempo.textContent = `Tiempo de procesamiento: ${progreso.segundos} s`;
    if (hilo && progreso.hilo) hilo.textContent = progreso.hilo;
  }

  async function consultarImportacion() {
    try {
      const respuesta = await fetch(vistaImportacion.dataset.consultaTrabajo, { headers: { Accept: 'application/json' } });
      if (!respuesta.ok || respuesta.redirected) throw new Error('Consulta no disponible');
      const progreso = await respuesta.json();
      pintar(progreso);
      if (!progreso.enCurso) {
        window.setTimeout(() => window.location.reload(), 600);
        return;
      }
      window.setTimeout(consultarImportacion, 500);
    } catch (error) {
      aviso.hidden = false;
    }
  }

  window.setTimeout(consultarImportacion, 400);
}
