// Gráficos de SISMO con Chart.js 4 (servido localmente; la política CSP no admite scripts externos).
// Cada <canvas data-grafico> trae el JSON calculado por el servidor: tipo, etiquetas, series, enlaces.
document.addEventListener('DOMContentLoaded', () => {
  const lienzos = document.querySelectorAll('canvas[data-grafico]');
  if (!lienzos.length) return;
  if (!window.Chart) {
    lienzos.forEach(c => {
      const aviso = document.createElement('p');
      aviso.className = 'ayuda';
      aviso.textContent = 'No se pudo cargar la librería de gráficos. Los valores siguen disponibles en la tabla de datos.';
      c.replaceWith(aviso);
    });
    return;
  }

  const Chart = window.Chart;
  const base = (document.querySelector('[data-base]')?.dataset.base || '/').replace(/\/$/, '');
  const numero = new Intl.NumberFormat('es-PE', { maximumFractionDigits: 2 });
  const sinMovimiento = window.matchMedia('(prefers-reduced-motion: reduce)').matches;
  const graficos = {};

  Chart.defaults.font.family = '"Segoe UI", Arial, sans-serif';
  Chart.defaults.font.size = 12;
  Chart.defaults.color = '#5d6f7c';
  Chart.defaults.borderColor = '#e6edf1';
  Chart.defaults.animation = sinMovimiento ? false : { duration: 450 };
  Chart.defaults.plugins.tooltip.backgroundColor = '#152b3b';
  Chart.defaults.plugins.tooltip.padding = 10;
  Chart.defaults.plugins.tooltip.cornerRadius = 6;
  Chart.defaults.plugins.tooltip.titleFont = { weight: '600' };

  // Fondo blanco al exportar PNG (el lienzo es transparente por defecto).
  const fondoBlanco = {
    id: 'fondoBlanco',
    beforeDraw(chart) {
      const { ctx } = chart;
      ctx.save();
      ctx.globalCompositeOperation = 'destination-over';
      ctx.fillStyle = '#ffffff';
      ctx.fillRect(0, 0, chart.width, chart.height);
      ctx.restore();
    }
  };

  const ejes = (g, horizontal) => {
    const comun = { grid: { color: '#edf2f5', drawTicks: false }, border: { display: false }, ticks: { padding: 6 } };
    const conteo = { ...comun, beginAtZero: true, ticks: { ...comun.ticks, precision: 0 }, title: { display: true, text: g.ejeY } };
    const categorias = { ...comun, grid: { display: false }, title: { display: false, text: g.ejeX },
      ticks: { ...comun.ticks, autoSkip: true, maxRotation: 0 } };
    return horizontal ? { x: conteo, y: categorias } : { x: categorias, y: conteo };
  };

  function configuracion(g) {
    const multiple = g.series.length > 1;
    const leyenda = { display: multiple, position: 'top', align: 'end',
      labels: { usePointStyle: true, pointStyle: 'rectRounded', boxWidth: 10, boxHeight: 10 } };

    if (g.tipo === 'doughnut') {
      const serie = g.series[0];
      const total = serie.valores.reduce((a, b) => a + b, 0);
      return {
        type: 'doughnut',
        data: { labels: g.etiquetas, datasets: [{ label: serie.nombre, data: serie.valores,
          backgroundColor: serie.colores, borderColor: '#ffffff', borderWidth: 2, hoverOffset: 6 }] },
        options: {
          maintainAspectRatio: false, cutout: '60%',
          plugins: {
            legend: { position: 'right', labels: { usePointStyle: true, pointStyle: 'rectRounded', padding: 14,
              generateLabels(chart) {
                return Chart.overrides.doughnut.plugins.legend.labels.generateLabels(chart).map(l => {
                  const v = serie.valores[l.index];
                  l.text = `${g.etiquetas[l.index]}  ${numero.format(v)} (${total ? Math.round(v * 100 / total) : 0} %)`;
                  return l;
                });
              } } },
            tooltip: { callbacks: { label: c => ` ${numero.format(c.parsed)} sismo(s) · ${total ? Math.round(c.parsed * 100 / total) : 0} %` } }
          }
        }
      };
    }

    if (g.tipo === 'scatter') {
      const serie = g.series[0];
      return {
        type: 'scatter',
        data: { datasets: [{ label: serie.nombre, data: serie.puntos.map(p => ({ x: p.x, y: p.y, etiqueta: p.etiqueta })),
          backgroundColor: 'rgba(37, 125, 224, 0.55)', borderColor: '#ffffff', borderWidth: 1, pointRadius: 5, pointHoverRadius: 7 }] },
        options: {
          maintainAspectRatio: false,
          scales: {
            x: { title: { display: true, text: g.ejeX }, grid: { color: '#edf2f5' }, border: { display: false }, suggestedMin: 2, suggestedMax: 8 },
            y: { title: { display: true, text: g.ejeY + ' · más profundo hacia abajo' }, reverse: true, beginAtZero: true,
              grid: { color: '#edf2f5' }, border: { display: false } }
          },
          plugins: { legend: { display: false },
            tooltip: { callbacks: { label: c => ` ${c.raw.etiqueta}: M ${numero.format(c.raw.x)}, ${numero.format(c.raw.y)} km` } } }
        }
      };
    }

    if (g.tipo === 'line') {
      const pocos = g.etiquetas.length <= 40;
      return {
        type: 'line',
        data: { labels: g.etiquetas, datasets: g.series.map(s => ({ label: s.nombre, data: s.valores,
          borderColor: s.colores[0], backgroundColor: s.colores[0], borderWidth: 2, tension: 0.25,
          pointRadius: pocos ? 3 : 0, pointHoverRadius: 6, fill: false })) },
        options: {
          maintainAspectRatio: false,
          interaction: { mode: 'index', intersect: false },
          scales: ejes(g, false),
          plugins: { legend: leyenda, tooltip: { callbacks: { label: c => ` ${c.dataset.label}: ${numero.format(c.parsed.y)}` } } }
        }
      };
    }

    // Barras verticales u horizontales: extremos redondeados de 4 px, separación entre barras.
    const horizontal = !!g.horizontal;
    return {
      type: 'bar',
      data: { labels: g.etiquetas, datasets: g.series.map(s => ({ label: s.nombre, data: s.valores,
        backgroundColor: s.colores.length > 1 ? s.colores : s.colores[0],
        borderRadius: 4, borderSkipped: 'start', maxBarThickness: horizontal ? 26 : 46,
        categoryPercentage: 0.82, barPercentage: 0.9 })) },
      options: {
        maintainAspectRatio: false,
        indexAxis: horizontal ? 'y' : 'x',
        scales: ejes(g, horizontal),
        onHover: (evento, elementos) => {
          const conEnlace = elementos.length && g.enlaces?.[elementos[0].index];
          evento.native.target.style.cursor = conEnlace ? 'pointer' : 'default';
        },
        plugins: { legend: leyenda,
          tooltip: { callbacks: { label: c => ` ${c.dataset.label}: ${numero.format(horizontal ? c.parsed.x : c.parsed.y)}` } } }
      }
    };
  }

  lienzos.forEach(lienzo => {
    let g;
    try {
      g = JSON.parse(lienzo.dataset.grafico);
    } catch (e) {
      return;
    }
    const config = configuracion(g);
    config.plugins = [fondoBlanco];
    config.options.responsive = true;
    config.options.onClick = (evento, elementos) => {
      if (!elementos.length || !g.enlaces || !g.enlaces[elementos[0].index]) return;
      window.location.href = base + g.enlaces[elementos[0].index];
    };
    if (g.tipo === 'doughnut' && g.enlaces?.length) {
      config.options.onHover = (evento, elementos) => {
        evento.native.target.style.cursor = elementos.length ? 'pointer' : 'default';
      };
    }
    graficos[g.clave] = new Chart(lienzo, config);
  });

  document.querySelectorAll('[data-descargar]').forEach(boton => {
    boton.addEventListener('click', () => {
      const grafico = graficos[boton.dataset.descargar];
      if (!grafico) return;
      const enlace = document.createElement('a');
      enlace.href = grafico.toBase64Image('image/png', 1);
      enlace.download = `sismo-${boton.dataset.descargar}.png`;
      document.body.append(enlace);
      enlace.click();
      enlace.remove();
    });
  });

  const imprimir = document.querySelector('[data-imprimir]');
  if (imprimir) {
    imprimir.addEventListener('click', () => {
      document.querySelectorAll('.grafico-tabla').forEach(d => { d.open = true; });
      window.print();
    });
  }
  window.addEventListener('beforeprint', () => Object.values(graficos).forEach(c => c.resize()));
  window.addEventListener('afterprint', () => Object.values(graficos).forEach(c => c.resize()));
});
