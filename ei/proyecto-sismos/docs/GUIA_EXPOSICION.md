# Guion de exposición · Evaluación Integral · Grupo 8 · NRC 3703

Video ejecutivo de **14:00 min** (máximo permitido: 15:00). Estructura exigida: Introducción, Problema, Arquitectura,
Demostración funcional, Seguridad, Hilos, Consumo de API y Conclusiones. Participan los cuatro integrantes.

Tiempo por integrante: Sebastián 3:30 · Adriano 3:15 · Fabrizio 3:45 · Luis 3:30.

## Cuadro de exposición

| Tiempo | Integrante | Sección | Qué muestra | Qué explica |
| --- | --- | --- | --- | --- |
| 0:00 – 1:15 | Sebastián | Introducción | PDF: carátula, integrantes y objetivo (secciones 1 y 2). | Presenta al grupo, el curso y SISMO. Resume la evolución PA1 → PA2 → PA3 → PA4 → EI. |
| 1:15 – 2:30 | Sebastián | Problema | PDF: problema, alcance, backlog y casos de uso (2, 3.5 y 3.6). | Reportes dispersos sin estado ni ubicación confiable. 62 historias: 45 terminadas y 12 casos de uso operativos. |
| 2:30 – 4:30 | Adriano | Arquitectura | PDF: diagrama de capas, modelo de datos y tecnologías (3.2). | Spring Boot MVC por capas, JPA y MySQL en Docker; seguridad transversal; librerías locales por CSP; dónde entran el hilo y la API. |
| 4:30 – 7:15 | Fabrizio | Demostración funcional I | App como admin: Sismos (búsqueda y paginación), nuevo sismo con estación, daño, seguimiento, bandeja, ficha de estación. | Flujo principal del negocio de principio a fin con datos persistidos. |
| 7:15 – 9:30 | Luis | Demostración funcional II | App: Panel, Reportes gráficos (11 gráficos, filtro, tabla, PNG, CSV, impresión) y Mapa. | Indicadores y reportes gráficos en funcionamiento (observación de la PA4) y visualización geográfica. |
| 9:30 – 10:45 | Luis | Seguridad | App: cierre de sesión, ingreso como lector, acceso denegado 403, registro y desactivación de un usuario. | Autenticación, tres roles, cada rol ve solo lo autorizado, BCrypt, CSRF y único administrador. |
| 10:45 – 12:00 | Adriano | Hilos | App: importar histórico 2023-2024 en segundo plano; barra de avance; navegar mientras procesa. | Qué proceso usa hilos, por qué fue necesario y qué beneficios aporta. |
| 12:00 – 13:00 | Fabrizio | Consumo de API | App: Mapa → Consultar USGS; lista y capa de eventos externos. | API USGS FDSN consumida desde el servidor: parámetros, caché, tiempos de espera y respaldo. |
| 13:00 – 14:00 | Sebastián | Conclusiones | PDF: calidad y conclusiones (3.10 y 5). | Logros, pruebas (73 automatizadas y 14 casos en navegador), lecciones y siguientes pasos. Cierre. |

Páginas del informe PDF (45 páginas) para mostrar en pantalla:

| Tema | Página |
| --- | --- |
| Carátula | 1 |
| 1. Integrantes | 3 |
| 2. Objetivo, problema y evolución PA1 → EI | 4 |
| Respuesta a la observación de la PA4 | 4 |
| 3.2 Arquitectura (diagrama) | 6 |
| Modelo de datos | 7 |
| 3.4 Reportes gráficos | 15 |
| 3.5 Historias de usuario | 22 |
| 3.6 Casos de uso | 25 |
| 3.7 Seguridad | 26 |
| 3.8 Hilos | 28 |
| 3.9 API USGS | 31 |
| 3.10 Calidad | 33 |
| 5. Conclusiones | 36 |

## Antes de grabar (una sola vez)

1. Docker Desktop encendido. En `proyecto-sismos`: `docker compose up -d --build`. Abrir http://localhost:18086/sismos-ei/login.
2. Entrar como `admin` → **Administrar → Importar datos** y cargar, en este orden, con el botón normal:
   `UBIGEOS_2022_1891_distritos.csv` (Ubigeos), `tipo_alerta.csv`, `tipo_dano.csv`, `demo/estaciones_demo.csv` (Estaciones),
   `demo/historico_sismos_2025_2026.csv` (Reportes sísmicos) y `demo/danos_demo.csv` (Reportes de daño).
3. **No** cargar `demo/historico_sismos_2023_2024.csv`: se importa en vivo en el bloque de hilos.
4. Si se ensayó antes, el sismo `SIS-EXPO-EI-001` ya existirá: usar `SIS-EXPO-EI-002` (o el siguiente libre).
5. Tener abiertos: el PDF del informe, y el navegador con la sesión cerrada (para mostrar el login).
6. Probar la conexión a Internet (para USGS). Si falla, el mapa sigue funcionando y se explica el respaldo (ver nota en el bloque de API).
7. Grabar a 1366×768 o 1920×1080 con zoom del navegador al 100 %. Cerrar notificaciones.

Cuentas locales: `admin` / `AdminLocal2026!`, `operador` / `OperadorLocal2026!`, `lector` / `LectorLocal2026!` (solo para el entorno local).

## Parlamentos sugeridos

### 0:00 – 1:15 · Sebastián · Introducción (PDF)

> Buenos días, profesor. Somos el grupo 8 del NRC 3703: Fabrizio Allcca, Luis Armas, Adriano Chirinos y yo, Sebastián Retamozo.
> Presentamos SISMO, el Sistema de Seguimiento y Gestión de Sismos del Perú. Empezamos en la PA1 con la planificación y el backlog,
> en la PA2 hicimos el prototipo, en la PA3 la aplicación Spring Boot, en la PA4 agregamos seguridad, los 1.891 distritos oficiales
> y el panel. En esta Evaluación Integral completamos el MVP: estaciones, seguimiento, mapa, reportes gráficos, hilos y una API externa.

### 1:15 – 2:30 · Sebastián · Problema (PDF)

> Los reportes de sismos llegan por llamada, correo o mensaje y quedan dispersos: no se sabe dónde ocurrió el evento, qué estación lo
> detectó, si ya se revisó ni qué daños hubo. SISMO centraliza ese registro y lo convierte en información para decidir.
> Nuestro backlog tiene 62 historias: 45 están terminadas y verificadas, más de las 20 que pide la guía, y 17 quedan como mejoras
> futuras. Definimos 12 casos de uso y los 12 están operativos; los vamos a ver en la demostración.

### 2:30 – 4:30 · Adriano · Arquitectura (PDF, diagrama de capas y modelo de datos)

> Usamos Java 21 con Spring Boot 3.5 en una arquitectura MVC por capas. Cada petición pasa primero por Spring Security; luego un
> controlador recibe los datos y arma la vista Thymeleaf; los servicios contienen las reglas de negocio y las transacciones; y los
> repositorios Spring Data JPA consultan MySQL 8.4. Todo corre en Docker Compose.
> El modelo tiene once tablas; la central es `sismo`, que pertenece a un distrito, tiene un tipo de alerta, puede tener una estación,
> y acumula daños y seguimiento. A la derecha del diagrama están las dos integraciones: un hilo dedicado para importar archivos y el
> cliente de la API de USGS. Por seguridad, Chart.js y Leaflet se sirven desde nuestra propia aplicación.

### 4:30 – 7:15 · Fabrizio · Demostración funcional I (app, cuenta admin)

1. Iniciar sesión como `admin`. «Entramos al panel; lo verá Luis en detalle.»
2. **Sismos**: buscar `Arequipa`, ordenar por magnitud, cambiar a 10 por página y pasar de página.
3. **+ Nuevo reporte**: código `SIS-EXPO-EI-001`, fecha y hora actuales, magnitud 4.6, profundidad 32,
   Lima → Lima → Lima, alerta Preventiva, canal Llamada, latitud -12.2, longitud -77.15, estación `EST-DEMO-LIM`. Guardar.
4. En el detalle: **Registrar daño** → Vivienda, 3, «Tres viviendas con fisuras leves». Guardar.
5. En **Seguimiento del evento**: estado *En verificación*, nota «Se contactó a la municipalidad». Registrar.
6. Menú **Seguimiento**: mostrar la cola (del más antiguo al más reciente, atrasados en rojo) y la actividad reciente con nuestra nota.
7. Menú **Estaciones** → `EST-DEMO-LIM`: el sismo nuevo aparece vinculado.

> Con esto recorrimos el flujo completo: registro con ubicación oficial y estación, afectación y seguimiento, todo guardado en MySQL.

### 7:15 – 9:30 · Luis · Demostración funcional II (app)

1. **Panel**: seis indicadores con «Cómo se interpreta», resumen por estado y tres gráficos. Pasar el mouse sobre una barra.
2. **Reportes gráficos** (responde a la observación de la PA4): «Todo el registro». Recorrer los 11 gráficos.
3. Filtrar **Departamento = Arequipa** → «Actualizar gráficos»: todo se recalcula.
4. Clic en una porción de *Estado de revisión* → abre el listado filtrado. Volver.
5. Abrir «Ver tabla de datos», descargar un **PNG**, **Exportar datos CSV** e **Imprimir / guardar PDF** (cancelar el diálogo).
6. **Mapa**: tamaño por magnitud, triángulos de estaciones, leyenda; clic en el punto de `SIS-EXPO-EI-001` → «Ver detalle».

> En la PA4 se observó que no se veían las gráficas en funcionamiento; ahora son once, con datos reales, filtros y exportación.

### 9:30 – 10:45 · Luis · Seguridad (app)

1. **Salir**. Entrar como `lector`: no aparece *Administrar* ni los botones de registro.
2. Escribir en la barra `…/sismos-ei/usuarios` → página **403**.
3. **Salir**. Entrar como `admin` → **Administrar → Usuarios** → **Nueva cuenta**: `analista1`, rol Operador, clave válida.
4. Desactivar `analista1` y mostrar que ya no puede iniciar sesión.

> Las contraseñas se guardan con BCrypt, todos los formularios llevan token CSRF, solo puede existir un administrador y cada rol
> ve únicamente lo que tiene permitido, tanto en el menú como en el servidor.

### 10:45 – 12:00 · Adriano · Hilos (app + PDF 3.8)

1. Como `admin`: **Administrar → Importar datos** → tipo *Reportes sísmicos (histórico)* → `demo/historico_sismos_2023_2024.csv`.
2. Pulsar **Importar en segundo plano**: aparece la barra «Fila X de 2.400», porcentaje, tiempo y el hilo `sismos-csv-1`.
3. Mientras avanza, abrir **Panel** en otra pestaña (la aplicación sigue respondiendo). Volver: *Completado*, 2.400 registros nuevos.

> **Qué:** la importación masiva del histórico usa un hilo dedicado, `sismos-csv-1`, creado con un ThreadPoolExecutor de un hilo y
> una cola de cuatro cargas. **Por qué:** procesar miles de filas en la misma petición deja al usuario esperando sin saber qué pasa
> y puede expirar. **Beneficios:** respuesta inmediata, barra de avance real, se sigue trabajando, las cargas no compiten porque se
> procesan en orden, y se mantiene la misma validación con transacción todo o nada.

### 12:00 – 13:00 · Fabrizio · Consumo de API (app)

1. **Mapa** → **Consultar USGS**: aparecen los eventos naranjas y la lista con lugar, magnitud y fecha.

> Consumimos la API FDSN del Servicio Geológico de Estados Unidos desde el servidor, en formato GeoJSON: Perú y alrededores, magnitud
> 3,5 o más, últimos 30 días. La respuesta se guarda 10 minutos en caché, hay tiempos de espera y, si USGS falla, mostramos la última
> respuesta o un aviso, sin afectar al resto del sistema. Sirve para contrastar nuestros reportes internos con un catálogo oficial.

*Si no hay Internet:* mostrar el aviso de indisponibilidad y explicar el respaldo; la capa interna sigue funcionando.

### 13:00 – 14:00 · Sebastián · Conclusiones (PDF 3.10 y 5)

> Logramos un MVP integrado: los diez módulos que pide la guía funcionan juntos. Comprobamos la calidad con 73 pruebas automatizadas
> y 14 casos ejecutados en un navegador real, sin errores. Aprendimos a separar responsabilidades por capas, a manejar concurrencia
> con control y a integrar servicios externos de forma tolerante a fallas. Como siguientes pasos quedan 17 historias, como adjuntar
> imágenes y notificaciones. Gracias por su atención.

## Recomendaciones

- Ensayar con cronómetro; si un bloque se alarga, recortar la parte de PDF, no la demostración.
- Hablar de lo que se ve en pantalla; no leer las tablas completas del informe.
- Los datos de demostración son sintéticos: decirlo si se pregunta; no presentarlos como sismos reales.
- No mostrar contraseñas reales ni datos personales en el video.
