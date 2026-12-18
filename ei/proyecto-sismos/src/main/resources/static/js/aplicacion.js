/* Opciones geográficas: una selección modifica únicamente sus listas dependientes. */
document.addEventListener('DOMContentLoaded', () => {
  document.querySelectorAll('[data-password-toggle]').forEach(boton => {
    const campo = document.getElementById(boton.dataset.passwordToggle);
    if (!campo) return;
    boton.hidden = false;
    boton.addEventListener('click', () => {
      const mostrar = campo.type === 'password';
      campo.type = mostrar ? 'text' : 'password';
      const etiqueta = mostrar ? 'Ocultar contraseña' : 'Mostrar contraseña';
      boton.setAttribute('aria-pressed', String(mostrar));
      boton.setAttribute('aria-label', etiqueta);
      boton.title = etiqueta;
    });
  });
  document.querySelectorAll('[data-cascada]').forEach(contenedor => {
    const departamento = contenedor.querySelector('[data-departamento]');
    const provincia = contenedor.querySelector('[data-provincia]');
    const distrito = contenedor.querySelector('[data-distrito]');
    const aviso = contenedor.querySelector('[data-cascada-aviso]');
    let provinciaSolicitud = 0, distritoSolicitud = 0;
    const limpiar = (select, texto) => { if (select) select.replaceChildren(new Option(texto, '')); };
    const cargar = async (select, ruta, clave, valor, texto, sigueVigente) => {
      if (!select) return;
      limpiar(select, valor ? 'Cargando opciones…' : texto);
      select.disabled = true;
      if (!valor) { select.disabled = false; return; }
      try {
        const url = new URL(ruta, window.location.origin); url.searchParams.set(clave, valor);
        const respuesta = await fetch(url, {headers:{Accept:'application/json'}, credentials:'same-origin'});
        if (!respuesta.ok) throw new Error('No se pudieron cargar las opciones.');
        const datos = await respuesta.json();
        if (!sigueVigente()) return;
        limpiar(select, datos.length ? texto : 'No hay opciones disponibles');
        datos.forEach(opcion => select.add(new Option(opcion.etiqueta, opcion.valor)));
        if (aviso) aviso.textContent = '';
      } catch (error) {
        if (!sigueVigente()) return;
        limpiar(select, 'No se pudieron cargar las opciones');
        if (aviso) aviso.textContent = 'No se pudo cargar la ubicación. Vuelve a seleccionar el departamento o la provincia.';
      } finally { if (sigueVigente()) select.disabled = false; }
    };
    if (departamento && provincia) departamento.addEventListener('change', () => {
      const actual = ++provinciaSolicitud; ++distritoSolicitud;
      limpiar(distrito, 'Selecciona primero una provincia');
      cargar(provincia, contenedor.dataset.provinciasUrl, 'dep', departamento.value, 'Selecciona una provincia', () => actual === provinciaSolicitud);
    });
    if (provincia && distrito) provincia.addEventListener('change', () => {
      const actual = ++distritoSolicitud;
      cargar(distrito, contenedor.dataset.distritosUrl, 'prov', provincia.value, 'Selecciona un distrito', () => actual === distritoSolicitud);
    });
  });
  document.querySelectorAll('[data-periodo-form]').forEach(form => {
    form.querySelectorAll('input[type=date]').forEach(input => input.addEventListener('change', () => {
      const atajo = form.querySelector('[name=periodo]'); if (atajo) atajo.value = '';
    }));
  });
  document.querySelectorAll('.menu-admin').forEach(menu => {
    document.addEventListener('click', event => { if (!menu.contains(event.target)) menu.open = false; });
    menu.addEventListener('keydown', event => { if (event.key === 'Escape') { menu.open = false; menu.querySelector('summary').focus(); } });
  });
  /* Un formulario POST se envía una sola vez: un doble clic no duplica el registro ni la importación. */
  const botonesEnvio = form => form.querySelectorAll('button:not([type=button]):not([type=reset]), input[type=submit]');
  document.querySelectorAll('form').forEach(form => {
    if (form.method !== 'post') return;
    form.addEventListener('submit', event => {
      if (form.dataset.enviando) { event.preventDefault(); return; }
      form.dataset.enviando = 'si';
      form.setAttribute('aria-busy', 'true');
      // Se deshabilita después del envío para conservar el formaction del botón pulsado.
      setTimeout(() => botonesEnvio(form).forEach(boton => { boton.disabled = true; }), 0);
    });
  });
  window.addEventListener('pageshow', event => {
    if (!event.persisted) return;
    document.querySelectorAll('form[data-enviando]').forEach(form => {
      delete form.dataset.enviando;
      form.removeAttribute('aria-busy');
      botonesEnvio(form).forEach(boton => { boton.disabled = false; });
    });
  });
});
