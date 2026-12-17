/*
 * Prueba reproducible de EI contra el navegador, Spring Security y MySQL reales.
 * Ejecutar con la aplicación ya iniciada: node scripts/prueba-navegador.cjs
 * Requiere Playwright disponible por NODE_PATH, Chromium y Docker Compose.
 * Crea exclusivamente datos sintéticos identificados por SIS-QA y qa; no borra tablas ni volúmenes.
 * Reinicia únicamente el servicio web de este Compose para comprobar persistencia.
 */
'use strict';
const { chromium } = require('playwright');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const crypto = require('node:crypto');
const { execFileSync } = require('node:child_process');

const root = path.resolve(__dirname, '..');
const out = path.join(root, 'evidencias');
const base = (process.env.EI_URL || 'http://localhost:18086/sismos-ei').replace(/\/$/, '');
const suffix = Date.now().toString().slice(-9);
let codigo = 'SIS-QA-' + suffix;
const cuentaQA = 'qa' + suffix;
const codigoEstacion = 'EST-QA-' + suffix;
const expectedSha = '96c90eab3a76272bdf1d6e2303b6d012d3161b644682f072393102ef72d3b908';
const credenciales = {
  admin: [process.env.ADMIN_USER || 'admin', process.env.ADMIN_PASSWORD || 'AdminLocal2026!'],
  operador: [process.env.OPERADOR_USER || 'operador', process.env.OPERADOR_PASSWORD || 'OperadorLocal2026!'],
  lector: [process.env.LECTOR_USER || 'lector', process.env.LECTOR_PASSWORD || 'LectorLocal2026!']
};
const prueba = {
  fecha: new Date().toISOString(), resultado: 'EN_CURSO', codigo, sismoId: null,
  pruebas: [], casos: [], controles: { datosSinteticos: true, borradoDeDatos: false }
};
fs.mkdirSync(out, { recursive: true });
let browser;
let admin;
let pagina;
let estacionId;
const erroresJS = [];

function sql(query) {
  // La consulta se entrega por stdin: no se construye una orden de shell con datos o contraseñas.
  return execFileSync('docker', ['compose', 'exec', '-T', 'db', 'sh', '-c',
    'MYSQL_PWD="$MYSQL_PASSWORD" mysql --default-character-set=utf8mb4 -u "$MYSQL_USER" -D "$MYSQL_DATABASE" --batch --raw --skip-column-names'],
  { cwd: root, input: query, encoding: 'utf8', timeout: 60000, stdio: ['pipe', 'pipe', 'pipe'] }).replace(/[\r\n]+$/, '');
}
function numero(query) { return Number(sql(query)); }
function filas(query) { const r = sql(query); return r ? r.split(/\r?\n/).map(l => l.split('\t')) : []; }
function ok(nombre) { prueba.pruebas.push({ nombre, resultado: 'APROBADO' }); }
function caso(id, nombre, precondicion, pasos, esperado, obtenido, evidencias) {
  prueba.casos.push({ id, nombre, precondicion, pasos, esperado, obtenido, evidencias });
}
function guardar() {
  fs.writeFileSync(path.join(out, 'pruebas-web-ei.json'), JSON.stringify(prueba, null, 2) + '\n', 'utf8');
}
async function capturar(nombre, page = pagina) {
  await page.screenshot({ path: path.join(out, nombre), fullPage: true });
}
async function capturaVisible(nombre, page = pagina) {
  await page.screenshot({ path: path.join(out, nombre) });
}
async function ir(ruta, page = pagina) {
  const response = await page.goto(base + ruta, { waitUntil: 'networkidle' });
  assert.equal(response.status(), 200, 'La pantalla ' + ruta + ' debe responder 200');
  return response;
}
async function graficosDibujados(page = pagina) {
  await page.waitForFunction(() => window.Chart && [...document.querySelectorAll('canvas[data-grafico]')].every(c => window.Chart.getChart(c)));
  return page.evaluate(() => [...document.querySelectorAll('canvas[data-grafico]')]
    .filter(c => window.Chart.getChart(c) && c.width > 0 && c.height > 0).length);
}
function formulario(page, selector) { return page.locator('form').filter({ has: page.locator(selector) }).first(); }
async function enviar(form, page = pagina) {
  const button = form.locator('button[type="submit"],input[type="submit"]').first();
  await Promise.all([page.waitForNavigation({ waitUntil: 'networkidle' }), button.click()]);
}
async function contexto() {
  const c = await browser.newContext({ viewport: { width: 1440, height: 1100 }, locale: 'es-PE' });
  c.on('page', p => p.on('pageerror', e => erroresJS.push(e.message)));
  return c;
}
async function login(c, rol, capture = false) {
  const page = await c.newPage();
  await ir('/login', page);
  if (capture) await capturar('01-login.png', page);
  const [username, password] = Array.isArray(rol) ? rol : credenciales[rol];
  await page.locator('[name="username"]').fill(username);
  await page.locator('[name="password"]').fill(password);
  await enviar(formulario(page, '[name="username"]'), page);
  assert.ok(!new URL(page.url()).pathname.endsWith('/login'), 'El inicio de sesión debe ser correcto');
  return page;
}
async function token(ruta, page = pagina) {
  const r = await page.request.get(base + ruta);
  assert.equal(r.status(), 200);
  const html = await r.text();
  const input = html.match(/<input\b[^>]*\bname="_csrf"[^>]*>/i);
  assert.ok(input, 'El formulario debe incluir CSRF');
  const valor = input[0].match(/\bvalue="([^"]+)"/i);
  assert.ok(valor);
  return valor[1];
}
async function post(ruta, campos, page = pagina) {
  return page.request.post(base + ruta, { form: { ...campos, _csrf: await token(ruta, page) }, maxRedirects: 0 });
}
async function importar(tipo, archivo, contenido) {
  await ir('/importaciones?tipo=' + tipo);
  await pagina.locator('[name="tipo"]').selectOption(tipo);
  await pagina.locator('[name="archivo"]').setInputFiles(contenido === undefined
    ? path.join(root, 'datos', archivo)
    : { name: archivo, mimeType: 'text/csv', buffer: Buffer.from(contenido, 'utf8') });
  await enviar(formulario(pagina, '[name="archivo"]'));
}
async function importacionCorrecta(tipo, archivo, contenido) {
  await importar(tipo, archivo, contenido);
  assert.equal(await pagina.locator('.aviso.error').count(), 0, 'La carga debe completarse: ' + archivo);
  assert.ok((await pagina.locator('body').innerText()).includes('Importación completada'));
}
function fechaLima() {
  return new Intl.DateTimeFormat('sv-SE', { timeZone: 'America/Lima', year: 'numeric', month: '2-digit',
    day: '2-digit', hour: '2-digit', minute: '2-digit', hour12: false }).format(new Date(Date.now() - 3600000)).replace(' ', 'T');
}
function camposSismo(code) {
  return { codigo: code, fechaHora: fechaLima(), magnitud: '4.20', profundidadKm: '35.00',
    referencia: 'A 15 km al sur de Lima. Dato sintético de pruebas.',
    departamento: '15', provincia: '1501', ubigeoId: String(numero("SELECT id FROM ubigeo WHERE codigo='150101'")),
    tipoAlertaId: String(numero("SELECT id FROM tipo_alerta WHERE codigo='PREV'")), canal: 'CORREO', estado: 'PENDIENTE',
    latitud: '-12.046374', longitud: '-77.042793', observaciones: 'Registro sintético generado por la prueba EI.' };
}
async function completarSismo(code) {
  const f = camposSismo(code);
  for (const name of ['codigo', 'fechaHora', 'magnitud', 'profundidadKm', 'referencia', 'latitud', 'longitud', 'observaciones']) {
    await pagina.locator('[name="' + name + '"]').fill(f[name]);
  }
  await pagina.locator('[name="departamento"]').selectOption(f.departamento);
  await pagina.locator('[name="provincia"] option[value="1501"]').waitFor({ state: 'attached' });
  await pagina.locator('[name="provincia"]').selectOption(f.provincia);
  await pagina.locator('[name="ubigeoId"] option[value="' + f.ubigeoId + '"]').waitFor({ state: 'attached' });
  await pagina.locator('[name="ubigeoId"]').selectOption(f.ubigeoId);
  for (const name of ['tipoAlertaId', 'canal', 'estado']) await pagina.locator('[name="' + name + '"]').selectOption(f[name]);
  if (estacionId) await pagina.locator('[name="estacionId"]').selectOption(String(estacionId));
}

async function pruebaEstacion() {
  await ir('/estaciones/nuevo');
  await pagina.locator('[name="codigo"]').fill(codigoEstacion);
  await pagina.locator('[name="nombre"]').fill('Estación de ensayo Lima');
  await pagina.locator('[name="latitud"]').fill('-12.046374');
  await pagina.locator('[name="longitud"]').fill('-77.042793');
  const distrito = String(numero("SELECT id FROM ubigeo WHERE codigo='150101'"));
  await pagina.locator('[name="departamento"]').selectOption('15');
  await pagina.locator('[name="provincia"] option[value="1501"]').waitFor({ state: 'attached' });
  await pagina.locator('[name="provincia"]').selectOption('1501');
  await pagina.locator('[name="ubigeoId"] option[value="' + distrito + '"]').waitFor({ state: 'attached' });
  await pagina.locator('[name="ubigeoId"]').selectOption(distrito);
  await enviar(formulario(pagina, '[name="codigo"]'));
  estacionId = numero("SELECT id FROM estacion WHERE codigo='" + codigoEstacion + "'");
  assert.ok(estacionId > 0, 'Se debe crear la estación con la ubicación elegida');
  await ir('/estaciones/' + estacionId + '/editar');
  await pagina.locator('[name="nombre"]').fill('Estación de ensayo Lima Centro');
  await enviar(formulario(pagina, '[name="codigo"]'));
  assert.equal(sql('SELECT nombre FROM estacion WHERE id=' + estacionId), 'Estación de ensayo Lima Centro');
  await ir('/estaciones/' + estacionId);
  await capturaVisible('11-estacion.png');
}

async function pruebaSeguimiento() {
  assert.equal(numero('SELECT estacion_id FROM sismo WHERE id=' + prueba.sismoId), estacionId);
  const estadoEstacion = '/estaciones/' + estacionId + '/estado';
  await ir(estadoEstacion);
  await enviar(pagina.locator('form[action$="/estado"]'));
  assert.equal(sql('SELECT estado FROM estacion WHERE id=' + estacionId), 'INACTIVO');
  assert.equal(numero('SELECT estacion_id FROM sismo WHERE id=' + prueba.sismoId), estacionId);
  await ir(estadoEstacion);
  await enviar(pagina.locator('form[action$="/estado"]'));
  assert.equal(sql('SELECT estado FROM estacion WHERE id=' + estacionId), 'ACTIVO');
  const contextoOperador = await contexto();
  const operador = await login(contextoOperador, 'operador');
  const ruta = '/sismos/' + prueba.sismoId;
  await ir(ruta, operador);
  const form = operador.locator('form[action$="/seguimiento"]');
  await form.locator('[name="estado"]').selectOption('VERIFICADO');
  await form.locator('[name="nota"]').fill('Nota de ensayo. Se revisó la información recibida.');
  await enviar(form, operador);
  const html = await operador.locator('main').innerText();
  assert.match(html, /Se revisó la información recibida/);
  assert.equal(sql('SELECT estado FROM sismo WHERE id=' + prueba.sismoId), 'VERIFICADO');
  assert.ok(numero('SELECT COUNT(*) FROM seguimiento_sismo WHERE sismo_id=' + prueba.sismoId) > 0);
  await operador.getByText('Nota de ensayo. Se revisó la información recibida.', {exact: true}).scrollIntoViewIfNeeded();
  await capturaVisible('12-seguimiento.png', operador);
  assert.equal((await operador.request.get(base + '/estaciones/nuevo', {maxRedirects: 0})).status(), 403);
  await contextoOperador.close();
  const contextoLector = await contexto();
  const lector = await login(contextoLector, 'lector');
  await ir(ruta, lector);
  assert.equal(await lector.locator('form[action$="/seguimiento"]').count(), 0);
  const denegado = await lector.request.post(base + ruta + '/seguimiento', {form: {
    _csrf: await token(ruta, lector), estado: 'DESCARTADO', nota: 'Prueba negativa del lector.'}});
  assert.equal(denegado.status(), 403);
  await contextoLector.close();
  ok('Estación persistida y vinculada; seguimiento por operador y escritura denegada a lector');
  caso('TC08', 'Estación vinculada al evento', 'Catálogo de ubigeos importado y cuenta ADMIN.',
    ['Crear una estación en Lima.', 'Editar su nombre.', 'Asociarla al alta de un sismo.', 'Desactivar y reactivar la estación.'],
    'La estación conserva el mismo ID y queda relacionada al sismo durante los cambios de estado.',
    'La estación se actualizó y el sismo conservó la relación en MySQL al desactivarla y reactivarla.', ['11-estacion.png']);
  caso('TC09', 'Seguimiento de un sismo con trazabilidad', 'Evento activo con estación, cuentas de operación y lectura.',
    ['Entrar como operador.', 'Añadir una nota y cambiar el estado a Verificado.', 'Consultar historial.', 'Intentar escribir como lector.'],
    'El estado actualizado y la nota quedan guardados. El lector consulta y obtiene 403 al escribir.',
    'MySQL y el detalle muestran el cambio. El POST de lector con token CSRF obtuvo 403.', ['12-seguimiento.png']);
}

async function pruebaHilos() {
  async function abrirTrabajo(archivo) {
    await ir('/importaciones?tipo=UBIGEO');
    await pagina.locator('[name="tipo"]').selectOption('UBIGEO');
    await pagina.locator('[name="archivo"]').setInputFiles(archivo);
    await Promise.all([pagina.waitForURL('**/importaciones/trabajos/*'),
      pagina.getByRole('button', {name: 'Importar en segundo plano'}).click()]);
    const ruta = new URL(pagina.url()).pathname;
    for (let i = 0; i < 40; i++) {
      const r = await pagina.request.get(new URL(ruta + '/estado', base).toString());
      assert.equal(r.status(), 200);
      const estado = await r.json();
      if (['COMPLETADO', 'RECHAZADO', 'FALLIDO'].includes(estado.estado)) {
        estado.barra = await pagina.locator('#progreso-barra').count() ? Number(await pagina.locator('#progreso-barra').getAttribute('value')) : null;
        return estado;
      }
      await new Promise(continuar => setTimeout(continuar, 500));
    }
    throw new Error('El trabajo no terminó dentro del plazo de comprobación');
  }
  const antes = numero('SELECT COUNT(*) FROM ubigeo');
  const trabajo = await abrirTrabajo(path.join(root, 'datos', 'UBIGEOS_2022_1891_distritos.csv'));
  assert.equal(trabajo.estado, 'COMPLETADO');
  assert.equal(trabajo.total, 1911, 'El avance recorre las 1911 filas del archivo: 1891 distritos, 16 notas y 4 vacías');
  assert.equal(trabajo.porcentaje, 100);
  assert.match(trabajo.hilo, /^sismos-csv-/, 'La carga debe ejecutarse en el hilo dedicado');
  await pagina.reload({waitUntil: 'domcontentloaded'});
  assert.equal(Number(await pagina.locator('#progreso-barra').getAttribute('value')), 100);
  await capturaVisible('13-hilos.png');
  const rechazo = await abrirTrabajo({name: 'invalido.csv', mimeType: 'text/csv', buffer: Buffer.from('columna\ninválida\n')});
  assert.equal(rechazo.estado, 'RECHAZADO');
  assert.equal(numero('SELECT COUNT(*) FROM ubigeo'), antes);
  prueba.controles.hilos = { completado: trabajo.estado, errorControlado: rechazo.estado, distritos: antes,
    filasInformadas: trabajo.total, porcentajeFinal: trabajo.porcentaje, hilo: trabajo.hilo, segundos: trabajo.segundos };
  ok('Importación en segundo plano validada con un archivo aprobado y otro rechazado');
  caso('TC10', 'Carga en un hilo dedicado', 'ADMIN y archivo de 1.891 distritos disponible.',
    ['Enviar CSV al trabajador.', 'Seguir la barra de avance (fila X de Y) hasta que termine.', 'Enviar archivo con cabecera inválida.', 'Comprobar el conteo territorial.'],
    'Trabajo completado en el hilo sismos-csv con avance 100 % y estado rechazado en segundo envío, sin cambios parciales.',
    'COMPLETADO en ' + trabajo.hilo + ' (' + trabajo.total + ' filas, 100 %) y RECHAZADO comprobados. El catálogo conserva ' + antes + ' distritos.', ['13-hilos.png']);
}

async function pruebaMapa() {
  await ir('/mapa?periodo=todo');
  await pagina.locator('.leaflet-container').waitFor();
  await pagina.locator('.leaflet-tile-pane canvas').first().waitFor({state: 'attached'});
  assert.ok(await pagina.locator('[data-punto-local][data-id="' + prueba.sismoId + '"]').count() === 1, 'El sismo creado debe aparecer en el mapa');
  const [respuesta] = await Promise.all([pagina.waitForResponse(r => r.url().endsWith('/api/mapa/usgs'), {timeout: 23000}),
    pagina.locator('[data-consultar-usgs]').click()]);
  assert.equal(respuesta.status(), 200);
  const datos = await respuesta.json();
  assert.ok(Array.isArray(datos.eventos), 'El endpoint debe entregar la colección');
  assert.ok(datos.eventos.length > 0 && datos.consultadoEn, 'Se requiere al menos un evento externo y fecha de consulta real');
  await pagina.locator('[data-resultados-usgs] li').first().waitFor();
  const estacionesActivas = numero("SELECT COUNT(*) FROM estacion WHERE estado='ACTIVO'");
  assert.equal(await pagina.locator('.leaflet-marker-pane .mapa-estacion').count(), estacionesActivas, 'Cada estación activa debe aparecer en el mapa');
  assert.equal(await pagina.locator('.mapa-leyenda').count(), 1);
  prueba.controles.mapa = { estacionesActivas };
  prueba.controles.api = { estado: datos.estado, consultadoEn: datos.consultadoEn, eventos: datos.eventos.length, fuente: datos.fuente };
  await capturaVisible('14-mapa.png');
  const punto = pagina.locator('[data-punto-local][data-id="' + prueba.sismoId + '"]');
  await punto.locator('[data-ubicar]').click();
  assert.equal(await pagina.locator('.leaflet-popup a[href$="/sismos/' + prueba.sismoId + '"]').count(), 1);
  ok('Mapa geográfico local y consumo USGS ejecutado');
  caso('TC11', 'Mapa y catálogo externo USGS', 'Sismo local con coordenadas válidas y servicio de Internet disponible.',
    ['Abrir el mapa autenticado.', 'Comprobar que la cartografía se renderiza.', 'Consultar USGS mediante el endpoint de SISMO.', 'Inspeccionar respuesta, fuente y fecha.'],
    'Mapa funcional y eventos de referencia diferenciados del catálogo interno.',
    'Mapa renderizado con ' + estacionesActivas + ' estaciones y ' + datos.eventos.length + ' eventos USGS devueltos por la API.', ['14-mapa.png']);
}
async function pruebaIngesta() {
  const bytes = fs.readFileSync(path.join(root, 'datos', 'UBIGEOS_2022_1891_distritos.csv'));
  assert.equal(crypto.createHash('sha256').update(bytes).digest('hex'), expectedSha);
  const original = new TextDecoder('windows-1252').decode(bytes).split(/\r?\n/).slice(1).filter(l => l.length > 0).map(l => l.split(';'));
  const territoriales = original.filter(r => /^\d{6}$/.test(r[0]));
  assert.equal(territoriales.length, 1891);
  assert.equal(new Set(territoriales.map(r => r[0])).size, 1891);
  assert.equal(original.filter(r => !r[0] && r[4] && /^\d+\//.test(r[4])).length, 16);
  assert.equal(original.filter(r => r.every(c => !c.trim())).length, 4);
  await importacionCorrecta('UBIGEO', 'UBIGEOS_2022_1891_distritos.csv');
  const primera = filas("SELECT filas_leidas,registros_nuevos,registros_existentes,notas,codificacion,sha256 FROM importacion WHERE tipo='UBIGEO' ORDER BY id DESC LIMIT 1")[0];
  assert.equal(Number(primera[0]), 1891); assert.equal(Number(primera[3]), 16);
  assert.match(primera[4], /1252/); assert.equal(primera[5], expectedSha);
  const codigosDB = new Set(filas('SELECT codigo FROM ubigeo').map(r => r[0]));
  assert.ok(territoriales.every(r => codigosDB.has(r[0])), 'Los 1891 códigos deben existir en MySQL');
  const catalogoDB = new Map(filas("SELECT codigo,nombre,departamento,provincia,COALESCE(capital,''),region_natural,COALESCE(nota,'') FROM ubigeo").map(r => [r[0], r]));
  const normalizar = s => s.trim().replace(/\s+/g, ' ').toUpperCase();
  const notasFuente = new Map(original.filter(r => !r[0] && r[4] && /^\d+\//.test(r[4]))
    .map(r => { const n = r[4].trim().match(/^(\d+)\/\s*(.+)$/); return [n[1], n[1] + '/ ' + n[2].trim().replace(/\s+/g, ' ')]; }));
  for (const r of territoriales) {
    const referencia = r[4].match(/^(.*?)\s*\/\s*(\d+)$/);
    const esperado = [r[0], normalizar(r[3]), normalizar(r[1]), normalizar(r[2]),
      normalizar(referencia ? referencia[1] : r[4]),
      { 1: 'COSTA', 2: 'SIERRA', 3: 'SELVA_ALTA', 4: 'SELVA_BAJA' }[r[5]],
      referencia ? notasFuente.get(referencia[2]) : ''];
    assert.deepEqual(catalogoDB.get(r[0]), esperado, 'Conservación de campos y nota del ubigeo ' + r[0]);
  }
  assert.equal(numero("SELECT COUNT(*) FROM ubigeo WHERE nota IS NOT NULL AND nota<>''"), 16);
  assert.equal(numero('SELECT COUNT(DISTINCT SUBSTRING(codigo,1,2)) FROM ubigeo'), 25);
  assert.equal(numero('SELECT COUNT(DISTINCT SUBSTRING(codigo,1,4)) FROM ubigeo'), 196);
  ok('Archivo original SHA-256 y carga de los 1891 distritos CP1252 con 16 notas');
  const antes = numero('SELECT COUNT(*) FROM ubigeo');
  await importacionCorrecta('UBIGEO', 'UBIGEOS_2022_1891_distritos.csv');
  assert.equal(numero('SELECT COUNT(*) FROM ubigeo'), antes);
  const recarga = filas("SELECT registros_nuevos,registros_existentes FROM importacion WHERE tipo='UBIGEO' ORDER BY id DESC LIMIT 1")[0];
  assert.deepEqual(recarga.map(Number), [0, 1891]);
  await capturar('03-ingesta.png');
  ok('Recarga idempotente: cero nuevos y 1891 existentes');
  const cab = 'IDDIST;NOMBDEP;NOMBPROV;NOMBDIST;NOM_CAPITAL (LEGAL);COD_ REG_NAT;REGION NATURAL\n';
  await importar('UBIGEO', 'qa-duplicado.csv', cab + territoriales[0].join(';') + '\n' + territoriales[0].join(';') + '\n');
  assert.ok(await pagina.locator('.aviso.error').count());
  assert.equal(numero('SELECT COUNT(*) FROM ubigeo'), antes);
  await importar('UBIGEO', 'qa-reversion.csv', cab + '990101;QA NUEVO;QA PROVINCIA;QA DISTRITO;QA CAPITAL;1;COSTA\nCODIGO;QA;QA;QA;QA;1;COSTA\n');
  assert.ok(await pagina.locator('.aviso.error').count());
  assert.equal(numero("SELECT COUNT(*) FROM ubigeo WHERE codigo='990101'"), 0);
  assert.equal(numero('SELECT COUNT(*) FROM ubigeo'), antes);
  ok('Duplicados y fila inválida cancelan el archivo completo sin cargas parciales');
  await importacionCorrecta('ALERTA', 'tipo_alerta.csv');
  await importacionCorrecta('DANO', 'tipo_dano.csv');
  prueba.controles.ubigeos = { sha256: expectedSha, codificacion: primera[4], distritosArchivo: 1891,
    presentesEnMySQL: territoriales.filter(r => codigosDB.has(r[0])).length, departamentos: 25, provincias: 196,
    notasLegales: 16, filasVaciasArchivo: 4, coberturaPorcentaje: 100, camposYNotasContrastados: 1891,
    recargaNuevos: 0, recargaExistentes: 1891, rollbackComprobado: true };
  caso('TC05', 'Ingesta completa e idempotente de ubigeos', 'Administrador autenticado; MySQL disponible y archivo original íntegro.',
    ['Cargar el archivo CP1252 original.', 'Consultar códigos, notas y unidades territoriales en MySQL.',
      'Reimportar el mismo archivo.', 'Enviar un código duplicado y un archivo con una fila nueva seguida de otra inválida.'],
    '1891 distritos, 16 notas y 4 filas vacías identificadas; recarga sin duplicación y error sin altas parciales.',
    'Los 1891 códigos están presentes; 25 departamentos y 196 provincias; recarga 0/1891; errores no cambian el conteo ni crean 990101.', ['03-ingesta.png', 'pruebas-web-ei.json']);
}
async function pruebaCrud() {
  await ir('/sismos/nuevo'); await completarSismo(codigo);
  await enviar(formulario(pagina, '[name="codigo"]'));
  assert.match(new URL(pagina.url()).pathname, /\/sismos\/\d+$/);
  const id = Number(new URL(pagina.url()).pathname.split('/').pop());
  prueba.sismoId = id;
  assert.equal(numero("SELECT COUNT(*) FROM sismo WHERE id=" + id + " AND codigo='" + codigo + "' AND activo=1"), 1);
  await capturar('05-sismo.png'); ok('Registro de Sismo con selección departamental, provincial y distrital en cascada');
  await ir('/sismos/' + id + '/editar');
  assert.equal(await pagina.locator('[name="codigo"]').inputValue(), codigo);
  await pagina.locator('[name="referencia"]').fill('Referencia corregida: Lima. Dato sintético de prueba.');
  await pagina.locator('[name="estado"]').selectOption('EN_VERIFICACION');
  await enviar(formulario(pagina, '[name="codigo"]'));
  assert.equal(sql('SELECT estado FROM sismo WHERE id=' + id), 'EN_VERIFICACION');
  assert.ok((await pagina.locator('main').innerText()).includes('Referencia corregida'));
  await ir('/sismos?q=' + codigo + '&estado=EN_VERIFICACION');
  assert.equal(await pagina.locator('tbody tr').filter({ hasText: codigo }).count(), 1);
  await ir('/sismos?q=' + codigo + '&estado=VERIFICADO');
  assert.equal(await pagina.locator('tbody tr').filter({ hasText: codigo }).count(), 0);
  ok('Edición conserva ID; búsqueda y estado combinados excluyen registros ajenos');
  const duplicado = await post('/sismos/nuevo', camposSismo(codigo));
  assert.equal(duplicado.status(), 200);
  assert.match(await duplicado.text(), /ya está registrado|ya existe/);
  assert.equal(numero("SELECT COUNT(*) FROM sismo WHERE codigo='" + codigo + "'"), 1);
  ok('Código de Sismo único también protegido en el servidor');
  caso('TC01', 'Registrar, consultar, editar y filtrar un sismo', 'Maestros importados y sesión de administrador.',
    ['Registrar ' + codigo + ' con Lima, alerta Preventiva y coordenadas.', 'Editar referencia y cambiar a En verificación.',
      'Buscar el código con estado coincidente y con otro estado.', 'Intentar repetir el código.'],
    'El sismo se guarda con ID estable, los cambios persisten y los filtros/unicidad se aplican.',
    'Sismo ID ' + id + ' persistido; referencia y estado corregidos; filtros combinados y duplicidad rechazados.', ['05-sismo.png']);
}
async function pruebaDano() {
  const id = prueba.sismoId;
  await ir('/sismos/' + id + '/danos/nuevo');
  await pagina.locator('[name="tipoDanoId"]').selectOption(String(numero("SELECT id FROM tipo_dano WHERE codigo='DAN-02'")));
  await pagina.locator('[name="cantidadAfectada"]').fill('0');
  await pagina.locator('[name="descripcion"]').fill('Tres viviendas con grietas. Registro sintético de pruebas.');
  const form = formulario(pagina, '[name="cantidadAfectada"]');
  await form.evaluate(f => { f.noValidate = true; }); // Comprueba Bean Validation, además del min del navegador.
  await enviar(form);
  assert.match(await pagina.locator('main').innerText(), /entero mayor que cero/);
  assert.equal(numero('SELECT COUNT(*) FROM reporte_dano WHERE sismo_id=' + id), 0);
  ok('Cantidad cero rechazada por el servidor sin guardar daño');
  await pagina.locator('[name="cantidadAfectada"]').fill('3');
  await enviar(formulario(pagina, '[name="cantidadAfectada"]'));
  assert.equal(numero('SELECT COUNT(*) FROM reporte_dano WHERE sismo_id=' + id + ' AND cantidad_afectada=3'), 1);
  assert.ok((await pagina.locator('main').innerText()).includes('Tres viviendas con grietas'));
  await capturar('06-dano.png');
  ok('Reporte de daño persistido y consultable dentro del mismo Sismo');
  const protegido = await post('/sismos/' + id + '/baja', {});
  assert.equal(protegido.status(), 302);
  assert.equal(numero('SELECT activo FROM sismo WHERE id=' + id), 1);
  caso('TC02', 'Validar y registrar un daño asociado', 'Sismo ' + codigo + ' activo y tipo Vivienda activo.',
    ['Enviar cantidad cero omitiendo solo la validación del navegador.', 'Comprobar que MySQL no registra la entrada.',
      'Corregir a tres y guardar.', 'Consultar el detalle e intentar dar de baja el sismo con daño.'],
    'El servidor rechaza cero, guarda tres asociado al evento y conserva disponible el sismo con daños.',
    'Cero rechazado sin inserción; un daño de tres viviendas asociado al ID ' + id + '; baja bloqueada.', ['06-dano.png']);
}
async function pruebaBaja() {
  const code = codigo + '-BAJA';
  const r = await post('/sismos/nuevo', camposSismo(code)); assert.equal(r.status(), 302);
  const id = numero("SELECT id FROM sismo WHERE codigo='" + code + "'");
  await ir('/sismos/' + id + '/baja');
  assert.ok((await pagina.locator('main').innerText()).includes(code));
  await enviar(pagina.locator('form[action$="/baja"]').first());
  assert.equal(numero('SELECT activo FROM sismo WHERE id=' + id), 0);
  await ir('/sismos/archivo?q=' + code);
  assert.ok((await pagina.locator('tbody').innerText()).includes(code));
  const duplicado = await post('/sismos/nuevo', camposSismo(code));
  assert.equal(duplicado.status(), 200); assert.match(await duplicado.text(), /ya está registrado/);
  await ir('/sismos/' + id + '/restaurar');
  assert.ok((await pagina.locator('main').innerText()).includes(code));
  await enviar(pagina.locator('form[action$="/restaurar"]').first());
  assert.equal(numero('SELECT activo FROM sismo WHERE id=' + id), 1);
  ok('Baja lógica, archivo, reserva del código y restauración con confirmación');
  prueba.controles.bajaRestauracion = { codigo: code, id, conservado: true, restaurado: true };
}
async function pruebaSeguridad() {
  const sinSesion = await contexto();
  const noAuth = await sinSesion.request.get(base + '/panel', { maxRedirects: 0 });
  assert.equal(noAuth.status(), 302); assert.match(noAuth.headers().location, /\/login/);
  assert.equal((await pagina.request.get(base + '/importaciones')).status(), 200);
  const operador = await contexto(); const p = await login(operador, 'operador');
  const denegado = await p.goto(base + '/importaciones', { waitUntil: 'networkidle' });
  assert.equal(denegado.status(), 403);
  await capturar('07-denegado.png', p);
  const csrf = await pagina.request.post(base + '/sismos/nuevo', { form: camposSismo(codigo + '-CSRF'), maxRedirects: 0 });
  assert.equal(csrf.status(), 403);
  assert.equal(numero("SELECT COUNT(*) FROM sismo WHERE codigo='" + codigo + "-CSRF'"), 0);
  const lector = await contexto(); const lp = await login(lector, 'lector');
  assert.equal((await lp.request.get(base + '/panel')).status(), 200);
  assert.equal((await lp.request.get(base + '/importaciones', { maxRedirects: 0 })).status(), 403);
  // LECTOR no puede abrir el formulario de alta; el token se toma de su formulario de cierre de sesión.
  const lectura = await lp.request.post(base + '/sismos/nuevo', { form: {
    ...camposSismo(codigo + '-LECTOR'), _csrf: await token('/panel', lp)
  }, maxRedirects: 0 });
  assert.equal(lectura.status(), 403);
  assert.equal(numero("SELECT COUNT(*) FROM sismo WHERE codigo='" + codigo + "-LECTOR'"), 0);
  assert.equal(numero("SELECT COUNT(*) FROM usuario WHERE rol='ADMIN'"), 1);
  assert.equal(numero("SELECT COUNT(*) FROM usuario WHERE password_hash NOT LIKE '$2%'"), 0);
  ok('Spring Security: ADMIN autorizado; visitante redirigido; Operador y Lector sin privilegio denegados por rol');
  ok('CSRF inválido bloqueado; contraseñas BCrypt y administrador único en MySQL');
  prueba.controles.seguridad = { administrador: 200, sinAutenticar: 302, operadorDenegadoPorRol: 403,
    lectorSoloConsulta: true, csrfSinToken: 403, administradores: 1, clavesEnHash: true };
  await sinSesion.close(); await operador.close(); await lector.close();
  caso('TC04', 'Autenticación, autorización y CSRF reales', 'Cuentas de demostración ADMIN, OPERADOR y LECTOR disponibles.',
    ['Abrir Panel sin cookies.', 'Abrir Importaciones como ADMIN.', 'Solicitar GET /importaciones como OPERADOR.',
      'Comprobar consulta de LECTOR e intento de escritura con token válido.', 'Enviar POST sin CSRF y revisar hashes/administrador en MySQL.'],
    'ADMIN 200; visitante 302 a login; rol sin privilegio 403; escritura/CSRF protegidos y claves en hash.',
    'Se observaron 200/302/403 correspondientes; LECTOR no escribió; CSRF bloqueado y un solo ADMIN con hashes BCrypt.', ['01-login.png', '07-denegado.png']);
}
async function pruebaUsuarios() {
  const clave = 'EnsayoSeguro2026!';
  await ir('/usuarios/nuevo');
  for (const [name, value] of Object.entries({ username: cuentaQA, nombre: 'Cuenta de ensayo EI', password: clave, confirmacion: clave })) {
    await pagina.locator('[name="' + name + '"]').fill(value);
  }
  await pagina.locator('[name="rol"]').selectOption('OPERADOR');
  await enviar(formulario(pagina, '[name="username"]'));
  assert.equal(numero("SELECT COUNT(*) FROM usuario WHERE username='" + cuentaQA + "' AND activo=1 AND rol='OPERADOR'"), 1);
  await capturar('08-usuarios.png');
  const sesionActiva = await contexto();
  const usuarioPage = await login(sesionActiva, [cuentaQA, clave]);
  assert.equal((await usuarioPage.request.get(base + '/panel')).status(), 200);
  const id = numero("SELECT id FROM usuario WHERE username='" + cuentaQA + "'");
  await ir('/usuarios/' + id + '/estado');
  await enviar(pagina.locator('form[action$="/estado"]').first());
  assert.equal(numero('SELECT activo FROM usuario WHERE id=' + id), 0);
  const revocada = await usuarioPage.request.get(base + '/panel', { maxRedirects: 0 });
  assert.equal(revocada.status(), 302, 'La cuenta desactivada debe perder también su sesión abierta');
  assert.match(revocada.headers().location, /\/login/);
  await sesionActiva.close();
  const c = await contexto(); const p = await c.newPage(); await ir('/login', p);
  await p.locator('[name="username"]').fill(cuentaQA); await p.locator('[name="password"]').fill(clave);
  await enviar(formulario(p, '[name="username"]'), p);
  assert.match(p.url(), /\/login\?error/); await c.close();
  await ir('/bitacora'); await capturar('09-bitacora.png');
  assert.ok(numero("SELECT COUNT(*) FROM bitacora WHERE usuario='" + credenciales.admin[0].replaceAll("'", "''") + "'") > 0);
  ok('Alta de cuenta, desactivación confirmada, revocación de sesión abierta, nuevo login bloqueado y bitácora');
  prueba.controles.seguridad.cuentaDesactivada = { usuario: cuentaQA, sesionAbiertaRevocada: true,
    respuestaSesionAnterior: revocada.status(), nuevoLoginBloqueado: true };
  const seguridad = prueba.casos.find(c => c.id === 'TC04');
  seguridad.pasos.push('Crear una cuenta de ensayo e iniciar sesión; desactivarla desde ADMIN y volver a solicitar Panel con la sesión anterior.');
  seguridad.obtenido += ' La cuenta de ensayo pierde su sesión abierta (302 a login) y no puede iniciar una sesión nueva.';
  seguridad.evidencias.push('08-usuarios.png', '09-bitacora.png');
}
async function codigosTabla() {
  return (await pagina.locator('tbody td.codigo').allTextContents()).map(t => t.trim()).filter(t => /^\d{6}$/.test(t));
}
async function pruebaPaginacion() {
  await ir('/catalogos/ubigeos?size=10&page=0&orden=codigo&dir=asc');
  const p1 = await codigosTabla(); assert.equal(p1.length, 10);
  assert.deepEqual(p1, filas('SELECT codigo FROM ubigeo ORDER BY codigo ASC LIMIT 10').map(r => r[0]));
  await capturar('04-ubigeos.png');
  // El enlace real, no solo una URL construida por la prueba, debe conservar tamaño y orden.
  const enlace = pagina.locator('.paginacion a[href*="page=1"]').first();
  await enlace.waitFor(); const href = await enlace.getAttribute('href');
  assert.match(href, /size=10/); assert.match(href, /orden=codigo/);
  await Promise.all([pagina.waitForNavigation({ waitUntil: 'networkidle' }), enlace.click()]);
  const p2 = await codigosTabla(); assert.equal(p2.length, 10); assert.ok(p2.every(c => !p1.includes(c)));
  const tamano25 = pagina.locator('.tamanos').getByRole('link', { name: '25', exact: true });
  await Promise.all([pagina.waitForNavigation({ waitUntil: 'networkidle' }), tamano25.click()]);
  assert.equal(new URL(pagina.url()).searchParams.get('size'), '25');
  assert.equal(new URL(pagina.url()).searchParams.get('page'), '0');
  const ordenar = pagina.locator('thead a[href*="orden=codigo"]').first();
  await Promise.all([pagina.waitForNavigation({ waitUntil: 'networkidle' }), ordenar.click()]);
  assert.equal(new URL(pagina.url()).searchParams.get('dir'), 'desc');
  const desc = await codigosTabla(); assert.equal(desc.length, 25);
  assert.deepEqual(desc, filas('SELECT codigo FROM ubigeo ORDER BY codigo DESC LIMIT 25').map(r => r[0]));
  await pagina.locator('[name="dep"]').selectOption('15');
  await pagina.locator('[name="prov"] option[value="1501"]').waitFor({ state: 'attached' });
  await enviar(formulario(pagina, '[name="q"]'));
  const tamano10 = pagina.locator('.tamanos').getByRole('link', { name: '10', exact: true });
  await Promise.all([pagina.waitForNavigation({ waitUntil: 'networkidle' }), tamano10.click()]);
  assert.equal(new URL(pagina.url()).searchParams.get('size'), '10');
  assert.ok((await codigosTabla()).every(c => c.startsWith('15')));
  const siguiente = pagina.locator('.paginacion a[href*="page=1"]').first();
  assert.match(await siguiente.getAttribute('href'), /dep=15/);
  await Promise.all([pagina.waitForNavigation({ waitUntil: 'networkidle' }), siguiente.click()]);
  assert.ok((await codigosTabla()).every(c => c.startsWith('15')));
  await capturar('10-paginacion.png');
  ok('Paginación real, tamaño 10/25, orden asc/desc y departamento conservado al navegar');
  prueba.controles.paginacion = { primeraPagina: p1, segundaPagina: p2, tamano25: desc.length, filtroConservado: '15' };
  caso('TC06', 'Paginar y ordenar ubigeos conservando filtros', '1891 distritos importados y usuario autenticado.',
    ['Abrir 10 registros ordenados por código.', 'Pulsar un enlace real a la página siguiente.',
      'Cambiar a 25 y orden descendente.', 'Filtrar Lima y avanzar conservando el filtro.'],
    'Las páginas no repiten filas; tamaño, orden y filtros corresponden a las consultas de MySQL.',
    'Páginas de 10 diferentes, 25 descendentes iguales a SQL y navegación filtrada a códigos 15.', ['04-ubigeos.png', '10-paginacion.png']);
}
async function pruebaPanel() {
  const header = 'codigo,fecha_hora,magnitud,profundidad_km,referencia,ubigeo,tipo_alerta,canal,estado,latitud,longitud,observaciones\n';
  const estados = ['PENDIENTE', 'EN_VERIFICACION', 'VERIFICADO', 'DESCARTADO'];
  const regiones = ['150101', '040101', '010101']; const alertas = ['INFO', 'PREV', 'ALER', 'EMER'];
  const csv = header + Array.from({ length: 12 }, (_, i) => [codigo + '-P' + String(i + 1).padStart(2, '0'),
    '2026-11-' + String(10 + i % 11).padStart(2, '0') + ' 10:30', (3 + i / 10).toFixed(2), '30',
    'Evento sintético para comprobar dashboard', regiones[i % 3], alertas[i % 4], 'CORREO', estados[i % 4], '', '', 'Prueba automática EI; no es evento real'].join(',')).join('\n') + '\n';
  await importacionCorrecta('SISMO', 'qa-panel.csv', csv);
  const where = "s.activo=1 AND s.fecha_hora>='2026-11-10' AND s.fecha_hora<'2026-11-21'";
  const join = ' FROM sismo s JOIN ubigeo u ON u.id=s.ubigeo_id JOIN tipo_alerta a ON a.id=s.tipo_alerta_id WHERE ';
  async function comprobar(dep = '') {
    await ir('/panel?desde=2026-11-10&hasta=2026-11-20' + (dep ? '&dep=' + dep : ''));
    const q = where + (dep ? " AND u.codigo LIKE '" + dep + "%'" : '');
    const r = filas("SELECT COUNT(*),COALESCE(SUM(s.estado='VERIFICADO'),0),COALESCE(SUM(s.estado='PENDIENTE' AND s.fecha_hora<CONVERT_TZ(UTC_TIMESTAMP(),'+00:00','-05:00')-INTERVAL 24 HOUR),0),COALESCE(MAX(s.magnitud),0)" + join + q)[0];
    const [total, verificados, atrasados, maximo] = r.map(Number);
    const esperado = [['Sismos registrados', String(total)], ['Tasa de verificación', String(total ? Math.round(verificados * 100 / total) : 0)],
      ['Pendientes atrasados', String(atrasados)], ['Magnitud máxima', String(maximo)],
      ['Alertas altas', String(numero('SELECT COUNT(*)' + join + q + ' AND a.prioridad>=3'))],
      ['Sismos con daños', String(numero('SELECT COUNT(DISTINCT s.id)' + join + q + ' AND EXISTS (SELECT 1 FROM reporte_dano d WHERE d.sismo_id=s.id)'))]];
    for (const [titulo, valor] of esperado) {
      const card = pagina.locator('article.kpi').filter({ has: pagina.locator('.kpi-titulo', { hasText: titulo }) }).first();
      const visible = (await card.locator('.kpi-valor .valor').innerText()).replace('%', '').trim();
      assert.equal(Number(visible.replace(',', '.')), Number(valor), titulo + ' debe coincidir con MySQL');
      assert.equal(await card.locator('details dt').count(), 4, 'Cada KPI debe explicar medida/cálculo/fuente/decisión');
    }
    assert.ok(await pagina.locator('.kpi-grid article.kpi').count() >= 4);
    assert.equal(await graficosDibujados(), 3, 'El panel debe dibujar sus tres gráficos con Chart.js');
    const sumaEstados = numero('SELECT COUNT(*)' + join + q);
    const estadosSQL = filas('SELECT s.estado,COUNT(*)' + join + q + ' GROUP BY s.estado');
    assert.equal(estadosSQL.reduce((n, row) => n + Number(row[1]), 0), sumaEstados);
    const grid = pagina.locator('.estados-grid'); assert.equal(await grid.count(), 1);
    let totalVisible = 0;
    const mapaEstados = Object.fromEntries(estadosSQL);
    for (const estado of estados) {
      const item = grid.locator('[data-estado="' + estado + '"]');
      assert.equal(await item.count(), 1, 'El resumen debe presentar el estado ' + estado);
      const visible = Number(await item.getAttribute('data-valor'));
      assert.equal(visible, Number(mapaEstados[estado] || 0)); totalVisible += visible;
    }
    assert.equal(totalVisible, total, 'Los cuatro conteos visibles deben sumar el total filtrado');
    return { total, verificados, atrasados, magnitudMaxima: maximo, estados: Object.fromEntries(estadosSQL), departamento: dep || 'todos' };
  }
  const todos = await comprobar(); await capturar('02-panel.png');
  const lima = await comprobar('15'); assert.ok(lima.total < todos.total, 'El filtro territorial debe cambiar el conjunto');
  await ir('/panel?desde=2026-11-20&hasta=2026-11-10');
  assert.match(await pagina.locator('main').innerText(), /posterior|últimos 12 meses/);
  ok('Dashboard: seis KPI y resumen por estado coinciden con MySQL; tres gráficos Chart.js y filtro territorial real');
  prueba.controles.dashboard = { todos, lima, graficos: 3, indicadoresMinimos: 6, rangoInversoControlado: true };
  caso('TC07', 'Dashboard operativo con datos reales de la aplicación', 'Doce eventos sintéticos nuevos de tres departamentos y cuatro estados.',
    ['Importar doce eventos fechados del 10 al 20/11/2026.', 'Consultar los seis KPI, explicaciones y tres gráficos.',
      'Comparar indicadores y estados con SQL.', 'Aplicar Lima y comprobar cambio.', 'Enviar un rango de fechas inverso.'],
    'Indicadores del mismo conjunto coincidentes con SQL; filtros efectivos, cuatro estados coherentes y rango inválido informado.',
    'Total ' + todos.total + ', verificados ' + todos.verificados + ', pendientes atrasados ' + todos.atrasados + ', magnitud máxima ' + todos.magnitudMaxima +
      '; Lima reduce a ' + lima.total + ' eventos. Seis KPI, tres gráficos Chart.js y rango inverso comprobados.', ['02-panel.png', 'pruebas-web-ei.json']);
}
async function pruebaReportes() {
  const desde = '2026-11-10'; const hasta = '2026-11-20';
  const join = ' FROM sismo s JOIN ubigeo u ON u.id=s.ubigeo_id WHERE s.activo=1 AND s.fecha_hora>=\'' + desde + '\' AND s.fecha_hora<\'2026-11-21\'';
  async function abrir(dep = '') {
    await ir('/reportes?desde=' + desde + '&hasta=' + hasta + (dep ? '&dep=' + dep : ''));
    assert.equal(await pagina.locator('.grafico-tarjeta').count(), 11, 'Deben presentarse los once reportes gráficos');
    assert.equal(await graficosDibujados(), await pagina.locator('canvas[data-grafico]').count(), 'Todo gráfico con datos debe dibujarse');
    assert.ok(await pagina.locator('canvas[data-grafico]').count() >= 8, 'La mayoría de gráficos debe tener datos en el rango');
    const total = numero('SELECT COUNT(*)' + join + (dep ? " AND u.codigo LIKE '" + dep + "%'" : ''));
    const visible = await pagina.locator('.resumen-ficha').first().locator('.resumen-valor').innerText();
    assert.equal(Number(visible.replace(/\D/g, '')), total, 'El total del reporte debe coincidir con MySQL');
    const estados = await pagina.evaluate(() => {
      const c = document.querySelector('canvas[data-grafico][id$="estados"]') || [...document.querySelectorAll('canvas[data-grafico]')]
        .find(x => JSON.parse(x.dataset.grafico).clave === 'estados');
      const g = JSON.parse(c.dataset.grafico); return Object.fromEntries(g.etiquetas.map((e, i) => [e, g.series[0].valores[i]]));
    });
    const sqlEstados = Object.fromEntries(filas('SELECT s.estado,COUNT(*)' + join + (dep ? " AND u.codigo LIKE '" + dep + "%'" : '') + ' GROUP BY s.estado'));
    const etiquetas = { PENDIENTE: 'Pendiente', EN_VERIFICACION: 'En verificación', VERIFICADO: 'Verificado', DESCARTADO: 'Descartado' };
    for (const [clave, etiqueta] of Object.entries(etiquetas)) assert.equal(estados[etiqueta], Number(sqlEstados[clave] || 0), etiqueta);
    return total;
  }
  const total = await abrir();
  await capturar('15-reportes.png');
  const lima = await abrir('15');
  assert.ok(lima < total, 'El filtro de departamento debe recalcular los once gráficos');
  await ir('/reportes?desde=' + desde + '&hasta=' + hasta);
  await graficosDibujados();
  const [descarga] = await Promise.all([pagina.waitForEvent('download'), pagina.locator('[data-descargar="estados"]').click()]);
  assert.match(descarga.suggestedFilename(), /\.png$/);
  const csv = await pagina.request.get(base + '/reportes/datos.csv?desde=' + desde + '&hasta=' + hasta);
  assert.equal(csv.status(), 200);
  const texto = (await csv.body()).toString('utf8');
  assert.ok(texto.startsWith('\uFEFFgrafico;categoria;serie;valor;desde;hasta;departamento;alerta'));
  const enlace = pagina.locator('.grafico-tabla').first();
  await enlace.locator('summary').click();
  assert.ok(await enlace.locator('tbody tr').count() > 0, 'Cada gráfico ofrece su tabla de datos');
  const contextoLector = await contexto();
  const lector = await login(contextoLector, 'lector');
  await ir('/reportes?desde=' + desde + '&hasta=' + hasta, lector);
  assert.equal(await graficosDibujados(lector), await lector.locator('canvas[data-grafico]').count());
  assert.equal(await lector.locator('.grafico-tarjeta').count(), 11);
  await contextoLector.close();
  prueba.controles.reportes = { total, lima, graficos: 11, csv: true, png: descarga.suggestedFilename() };
  ok('Once reportes gráficos Chart.js coherentes con MySQL, filtrables y exportables (PNG y CSV)');
  caso('TC12', 'Reportes gráficos en funcionamiento', 'Eventos del 10 al 20/11/2026 en varios departamentos; cuentas ADMIN y LECTOR.',
    ['Abrir Reportes gráficos con el rango.', 'Comparar total y estados con SQL.', 'Filtrar Lima.', 'Descargar un gráfico en PNG y los datos en CSV.', 'Abrir como lector.'],
    'Once gráficos dibujados con datos de MySQL; el filtro recalcula; exportaciones disponibles para los tres perfiles.',
    'Total ' + total + ' y Lima ' + lima + ' coinciden con SQL; 11 reportes, cada uno con datos dibujado por Chart.js; PNG ' + descarga.suggestedFilename() + ' y CSV con BOM.', ['15-reportes.png']);
}

async function pruebaBandeja() {
  const contextoOperador = await contexto();
  const operador = await login(contextoOperador, 'operador');
  await ir('/seguimiento', operador);
  const pendientes = numero("SELECT COUNT(*) FROM sismo WHERE activo=1 AND estado='PENDIENTE'");
  const verificacion = numero("SELECT COUNT(*) FROM sismo WHERE activo=1 AND estado='EN_VERIFICACION'");
  const tarjetas = operador.locator('.seguimiento-resumen a');
  assert.equal(Number(await tarjetas.nth(1).locator('strong').innerText()), pendientes);
  assert.equal(Number(await tarjetas.nth(2).locator('strong').innerText()), verificacion);
  const masAntiguo = sql("SELECT codigo FROM sismo WHERE activo=1 AND estado IN ('PENDIENTE','EN_VERIFICACION') ORDER BY fecha_hora, id LIMIT 1");
  assert.equal((await operador.locator('table tbody tr').first().locator('.codigo').innerText()).trim(), masAntiguo);
  await capturar('16-bandeja-seguimiento.png', operador);
  await contextoOperador.close();
  ok('Bandeja de seguimiento: conteos coinciden con MySQL y la cola empieza por el evento abierto más antiguo');
  caso('TC13', 'Bandeja de seguimiento de eventos', 'Eventos pendientes y en verificación; cuenta OPERADOR.',
    ['Entrar como operador.', 'Abrir Seguimiento.', 'Comparar tarjetas con SQL.', 'Revisar el primer evento de la cola.'],
    'Solo aparecen eventos abiertos, del más antiguo al más reciente, con acceso al registro de seguimiento.',
    pendientes + ' pendientes y ' + verificacion + ' en verificación coinciden con MySQL; primer evento ' + masAntiguo + '.', ['16-bandeja-seguimiento.png']);
}

async function pruebaEstacionesCsv() {
  const cab = 'codigo,nombre,ubigeo,latitud,longitud,estado\n';
  const csv = cab + codigoEstacion + '-C1,Estación CSV de ensayo Ica,110101,-14.067800,-75.728600,ACTIVO\n'
    + codigoEstacion + '-C2,Estación CSV de ensayo Tacna,230101,-18.014000,-70.253000,INACTIVO\n';
  const antes = numero('SELECT COUNT(*) FROM estacion');
  await importacionCorrecta('ESTACION', 'qa-estaciones.csv', csv);
  assert.equal(numero('SELECT COUNT(*) FROM estacion'), antes + 2);
  assert.equal(sql("SELECT estado FROM estacion WHERE codigo='" + codigoEstacion + "-C2'"), 'INACTIVO');
  await importacionCorrecta('ESTACION', 'qa-estaciones.csv', csv);
  assert.equal(numero('SELECT COUNT(*) FROM estacion'), antes + 2, 'La recarga de estaciones no duplica');
  await importar('ESTACION', 'qa-estaciones-error.csv', cab + codigoEstacion + '-C3,Ubigeo inexistente,999999,-12,-77,ACTIVO\n');
  assert.ok(await pagina.locator('.aviso.error').count());
  assert.equal(numero("SELECT COUNT(*) FROM estacion WHERE codigo='" + codigoEstacion + "-C3'"), 0);
  ok('Importación de estaciones por CSV: altas, recarga idempotente y rechazo sin cambios parciales');
  caso('TC14', 'Importar estaciones de monitoreo por CSV', 'Ubigeos cargados y cuenta ADMIN.',
    ['Importar dos estaciones (una inactiva).', 'Reimportar el mismo archivo.', 'Importar una fila con ubigeo inexistente.'],
    'Dos altas, recarga sin duplicados y archivo inválido rechazado completo.',
    'Conteo ' + antes + ' → ' + (antes + 2) + '; estado INACTIVO conservado; error informado sin altas.', ['pruebas-web-ei.json']);
}

async function pruebaPersistencia() {
  const antes = filas('SELECT s.id,s.codigo,s.activo,COUNT(d.id) FROM sismo s LEFT JOIN reporte_dano d ON d.sismo_id=s.id WHERE s.id=' + prueba.sismoId + ' GROUP BY s.id,s.codigo,s.activo')[0];
  assert.equal(Number(antes[3]), 1);
  execFileSync('docker', ['compose', 'restart', 'web'], { cwd: root, encoding: 'utf8', timeout: 90000, stdio: ['ignore', 'pipe', 'pipe'] });
  let listo = false;
  for (let i = 0; i < 45; i++) {
    try { const r = await admin.request.get(base + '/login', { timeout: 4000 }); if (r.status() === 200) { listo = true; break; } } catch (_) { /* todavía arranca */ }
    await new Promise(r => setTimeout(r, 1000));
  }
  assert.ok(listo, 'Spring Boot debe volver a estar disponible después del reinicio');
  const despues = filas('SELECT s.id,s.codigo,s.activo,COUNT(d.id) FROM sismo s LEFT JOIN reporte_dano d ON d.sismo_id=s.id WHERE s.id=' + prueba.sismoId + ' GROUP BY s.id,s.codigo,s.activo')[0];
  assert.deepEqual(despues, antes);
  await admin.clearCookies(); pagina = await login(admin, 'admin');
  await ir('/sismos/' + prueba.sismoId);
  assert.ok((await pagina.locator('main').innerText()).includes('Tres viviendas con grietas'));
  assert.ok((await pagina.locator('main').innerText()).includes('Se revisó la información recibida'));
  assert.equal(numero('SELECT estacion_id FROM sismo WHERE id=' + prueba.sismoId), estacionId);
  ok('Sismo, daño, estación vinculada y seguimiento persisten tras reiniciar únicamente web');
  prueba.controles.persistenciaTrasReinicio = { servicio: 'web', antes, despues, mismoId: true, danoConsultable: true };
  caso('TC03', 'Baja, restauración y persistencia', 'Sismo sin daños para baja y otro con daño para consulta persistente.',
    ['Confirmar baja lógica del registro de prueba.', 'Comprobar archivo y código reservado.', 'Confirmar restauración.',
      'Reiniciar únicamente web, volver a iniciar sesión y consultar el sismo con su daño.'],
    'Baja conserva datos, restauración vuelve al listado y reiniciar no elimina el evento ni su daño.',
    'Baja y restauración verificadas en MySQL; antes y después del reinicio se conservan ID ' + prueba.sismoId + ' y un daño consultable.', ['05-sismo.png', '06-dano.png', 'pruebas-web-ei.json']);
}

(async () => {
  // No arranca infraestructura ni modifica su configuración: la prepara quien ejecuta el proyecto.
  browser = await chromium.launch({ headless: true });
  admin = await contexto(); pagina = await login(admin, 'admin', true);
  ok('Arranque Spring Boot y formulario de autenticación Thymeleaf');
  if (process.env.EI_CONTINUAR_MAPA === '1') {
    const previa = JSON.parse(fs.readFileSync(path.join(out, 'pruebas-web-ei.json'), 'utf8'));
    assert.ok(previa.casos.some(c => c.id === 'TC10') && previoIdValido(previa.sismoId), 'Se requiere haber completado los flujos previos al mapa');
    Object.assign(prueba, previa, {resultado: 'EN_CURSO'});
    delete prueba.error;
    codigo = previa.codigo;
    estacionId = numero('SELECT estacion_id FROM sismo WHERE id=' + previa.sismoId);
    assert.ok(estacionId > 0);
    prueba.casos = prueba.casos.filter(c => !['TC11', 'TC03'].includes(c.id));
  } else {
    await pruebaIngesta(); await pruebaEstacion(); await pruebaCrud(); await pruebaDano(); await pruebaBaja();
    await pruebaSeguridad(); await pruebaUsuarios();
    await pruebaPaginacion(); await pruebaPanel(); await pruebaReportes(); await pruebaSeguimiento(); await pruebaBandeja();
    await pruebaEstacionesCsv(); await pruebaHilos();
  }
  await pruebaMapa(); await pruebaPersistencia();
  assert.deepEqual(erroresJS, [], 'El recorrido no debe producir errores JavaScript');
  ok('Sin errores JavaScript durante el recorrido');
  prueba.resultado = 'APROBADO'; guardar();
  console.log(JSON.stringify({ resultado: prueba.resultado, comprobaciones: prueba.pruebas.length, casos: prueba.casos.length,
    codigo: prueba.codigo, sismoId: prueba.sismoId, archivo: path.join(out, 'pruebas-web-ei.json') }));
})().catch(error => {
  prueba.resultado = 'FALLIDO'; prueba.error = error.message;
  guardar(); console.error('Prueba EI fallida: ' + error.stack); process.exitCode = 1;
}).finally(async () => { if (browser) await browser.close(); });

function previoIdValido(id) { return Number.isSafeInteger(id) && id > 0; }
