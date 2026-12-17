# Guion de exposición · Evaluación Integral · Grupo 8 · NRC 3703

Video ejecutivo de **14:15 min** (máximo permitido: 15:00). Cada integrante graba su parte **por separado** y habla una sola vez, en el orden **Sebastián → Adriano → Fabrizio → Luis**. Luego se unen los cuatro videos.

Estructura exigida por la guía: Introducción, Problema, Arquitectura, Demostración funcional, Seguridad, Hilos, Consumo de API y Conclusiones.

## Cuadro de exposición

| Tiempo | Integrante | Sección | Qué muestra | Qué explica |
| --- | --- | --- | --- | --- |
| 0:00 – 1:15 | Sebastián | Introducción | PDF: carátula, objetivo y evolución PA1 → EI. | Presenta al grupo, el curso y SISMO; evolución del proyecto y respuesta a la observación de la PA4. |
| 1:15 – 2:45 | Sebastián | Problema | PDF: problema, backlog (3.5) y casos de uso (3.6). | Reportes dispersos sin ubicación ni seguimiento. 62 historias: 45 terminadas; 12 casos de uso operativos. |
| 2:45 – 6:00 | Adriano | Arquitectura | PDF: diagrama de capas y modelo de datos (3.2) y código en el editor. | Spring Boot MVC por capas, Spring Security, JPA y MySQL en Docker; paquetes del código; dónde entran el hilo y la API. |
| 6:00 – 10:15 | Fabrizio | Demostración funcional | App como admin: sismos, nuevo reporte con estación, daño, seguimiento, bandeja, estación, panel, 11 reportes gráficos y mapa. | Flujo completo del negocio con datos persistidos; reportes gráficos en funcionamiento (observación de la PA4). |
| 10:15 – 11:45 | Luis | Seguridad | App: lector sin opciones de administración, acceso denegado, nueva cuenta, desactivación y rechazo del ingreso. | Autenticación, tres roles, cada rol ve solo lo autorizado, BCrypt, CSRF, único administrador y bitácora. |
| 11:45 – 13:00 | Luis | Hilos | App: importación de 2.400 sismos en segundo plano con barra de avance. | Qué proceso usa hilos, por qué fue necesario y qué beneficios aporta. |
| 13:00 – 13:40 | Luis | Consumo de API | App: Mapa → Consultar USGS. | API USGS FDSN desde el servidor: parámetros, caché, tiempos de espera y respaldo. |
| 13:40 – 14:15 | Luis | Conclusiones | PDF: conclusiones (5). | Logros, pruebas (73 automatizadas y 14 casos en navegador) y aprendizajes. Cierre. |

## Partes y archivos para cada integrante

| Parte | Integrante | Secciones | Tramo | Duración de su video | Archivos que recibe |
| --- | --- | --- | --- | --- | --- |
| 1 | Sebastián Retamozo | Introducción y Problema | 0:00 – 2:45 | 2:45 | `0_Cuadro_y_coordinacion_EI.pdf`, `1_Sebastian_Introduccion_y_Problema.pdf`, `EI_Registro_Interno_de_Sismos_NRC_3703.pdf` |
| 2 | Adriano Chirinos | Arquitectura | 2:45 – 6:00 | 3:15 | `0_Cuadro_y_coordinacion_EI.pdf`, `2_Adriano_Arquitectura.pdf`, `EI_Registro_Interno_de_Sismos_NRC_3703.pdf`, `EI_Proyecto_Sismos_NRC_3703.zip` |
| 3 | Fabrizio Allcca | Demostración funcional | 6:00 – 10:15 | 4:15 | `0_Cuadro_y_coordinacion_EI.pdf`, `3_Fabrizio_Demostracion_funcional.pdf`, `EI_Proyecto_Sismos_NRC_3703.zip` |
| 4 | Luis Armas | Seguridad, Hilos, Consumo de API y Conclusiones | 10:15 – 14:15 | 4:00 | `0_Cuadro_y_coordinacion_EI.pdf`, `4_Luis_Seguridad_Hilos_API_Conclusiones.pdf`, `EI_Proyecto_Sismos_NRC_3703.zip`, `EI_Registro_Interno_de_Sismos_NRC_3703.pdf` |

Los guiones individuales en PDF están en `entregables/guiones-ei/` del repositorio.

## Páginas del informe (45 páginas)

| Tema | Página |
| --- | --- |
| Carátula | 1 |
| 2. Objetivo de la actividad | 4 |
| Problema que resuelve | 4 |
| 3.2 Arquitectura de la solución | 6 |
| Modelo de datos | 7 |
| 3.4 Reportes gráficos | 15 |
| 3.5 Historias de usuario | 22 |
| 3.6 Casos de uso implementados | 25 |
| 3.7 Seguridad de la aplicación | 26 |
| 3.8 Programación concurrente (hilos) | 28 |
| 3.9 Consumo de servicios externos mediante API | 31 |
| 3.10 Calidad del sistema | 33 |
| 5. Conclusiones | 36 |

## Reglas para grabar (todos)

- Graba tu parte **por separado**: pantalla completa y tu voz (Clipchamp, incluido en Windows 11, u OBS Studio). Si el grupo decide usar cámara, la usan los cuatro.
- Pantalla en 1920×1080 (o 1366×768). Navegador y PDF al 100 % o «ajustar a la ventana». Activa «No molestar» para que no salgan notificaciones.
- Empieza directamente con tu frase de entrada y termina con tu frase de cierre. Deja un segundo de silencio al inicio y al final para cortar.
- Respeta tu duración (±15 s). El video final no puede pasar de 15:00.
- Graba en un lugar silencioso y prueba el audio antes.
- No muestres contraseñas reales, correos personales ni otras pestañas o programas.
- Guarda en MP4 con el nombre de tu parte (`Parte1_Sebastian.mp4`, `Parte2_Adriano.mp4`, `Parte3_Fabrizio.mp4`, `Parte4_Luis.mp4`) y envíalo a quien une el video.

## Unir los cuatro videos

1. Abrir Clipchamp → **Crear un video nuevo** → importar los cuatro MP4.
2. Arrastrarlos a la línea de tiempo en orden 1, 2, 3, 4 y recortar silencios al inicio y al final de cada uno.
3. Exportar en 1080p. Revisar que dure 15:00 o menos, que se escuche bien y que se lea la pantalla.

## Preparar la aplicación (Fabrizio y Luis)

1. Instala **Docker Desktop** y ábrelo; espera a que indique que está en ejecución.
2. Descomprime `EI_Proyecto_Sismos_NRC_3703.zip`. Entra a la carpeta `proyecto-sismos` (la que tiene `compose.yaml`), clic derecho en un espacio vacío → **Abrir en Terminal**.
3. Ejecuta `docker compose up -d --build`. La primera vez tarda varios minutos.
4. Abre `http://localhost:18086/sismos-ei/login` y entra con `admin` / `AdminLocal2026!`.
5. **Administrar → Importar datos**: elige el tipo, el archivo de la carpeta `datos` y pulsa **Importar archivo**, en este orden: Ubigeos oficiales → `UBIGEOS_2022_1891_distritos.csv`; Tipos de alerta → `tipo_alerta.csv`; Tipos de daño → `tipo_dano.csv`; Estaciones de monitoreo → `demo/estaciones_demo.csv`; Reportes sísmicos (histórico) → `demo/historico_sismos_2025_2026.csv`; Reportes de daño → `demo/danos_demo.csv`.
6. No cargues `demo/historico_sismos_2023_2024.csv`: Luis lo importa en vivo en su parte.

Cuentas locales: `admin` / `AdminLocal2026!`, `operador` / `OperadorLocal2026!`, `lector` / `LectorLocal2026!` (solo para el entorno local).

## Parte 1 · Sebastián Retamozo · Introducción y Problema

Tramo del video final: **0:00 – 2:45** · Tu video dura **2:45**.  
Antes: nadie (abres el video) · Después: Adriano (Arquitectura).

**Necesitas:** El informe PDF `EI_Registro_Interno_de_Sismos_NRC_3703.pdf`. No necesitas la aplicación.

**Antes de grabar:**

- Abre el PDF en pantalla completa o con «ajustar a la ventana».
- Ubica las páginas 1, 4, 22 y 25.
- Ensaya en voz alta con cronómetro: 2:45.

| Tiempo (tu video) | En pantalla | Qué decir |
| --- | --- | --- |
| 0:00 – 0:25 | PDF, página 1 (carátula). | «Buenos días, profesor. Somos el grupo 8 del NRC 3703 del curso Desarrollo de Aplicaciones Empresariales Avanzado: Fabrizio Allcca, Luis Armas, Adriano Chirinos y yo, Sebastián Retamozo. Les presentamos SISMO, el Sistema de Seguimiento y Gestión de Sismos del Perú.» |
| 0:25 – 1:15 | Página 4: objetivo y tabla «Evolución desde la PA1 hasta la EI». | «Nuestro objetivo fue construir una aplicación empresarial completa e integrada para registrar, seguir y analizar sismos. Es la evolución de todo el curso: en la PA1 planificamos el backlog; en la PA2 hicimos el prototipo con base de datos; en la PA3 lo migramos a Spring Boot; y en la PA4 agregamos seguridad, los 1.891 distritos oficiales y el panel. En esta Evaluación Integral completamos el MVP con estaciones, seguimiento, mapa, reportes gráficos, hilos y una API externa. Además, atendimos la observación de la PA4: ahora los reportes gráficos se ven funcionando.» |
| 1:15 – 1:55 | Página 4: «Problema que resuelve». | «¿Qué problema resolvemos? Los reportes de sismos llegan por llamada, correo o mensaje y quedan dispersos. No se sabe con certeza dónde ocurrió el evento, qué estación lo detectó, si alguien ya lo revisó ni qué daños causó. SISMO centraliza ese registro con una ubicación oficial, le hace seguimiento hasta verificarlo y lo convierte en indicadores y reportes para tomar decisiones.» |
| 1:55 – 2:25 | Página 22: tabla de indicadores del backlog (3.5). | «Para organizarlo usamos un backlog de 62 historias de usuario: 45 están terminadas y verificadas, más de las 20 que pide la guía, y 17 quedan como mejoras futuras, por ejemplo adjuntar fotos o enviar notificaciones.» |
| 2:25 – 2:45 | Página 25: tabla de casos de uso (3.6). | «Definimos 12 casos de uso, desde iniciar sesión hasta analizar reportes gráficos, y los 12 están operativos. Ahora Adriano les explica cómo está construido el sistema.» |

## Parte 2 · Adriano Chirinos · Arquitectura

Tramo del video final: **2:45 – 6:00** · Tu video dura **3:15**.  
Antes: Sebastián (Introducción y Problema) · Después: Fabrizio (Demostración funcional).

**Necesitas:** El informe PDF. El ZIP descomprimido y la carpeta `proyecto-sismos` abierta en VS Code o IntelliJ. No necesitas Docker ni la aplicación funcionando.

**Antes de grabar:**

- En el editor despliega `src/main/java/pe/isil/sismos` y sube el tamaño de letra para que se lea en el video.
- En el PDF ubica las páginas 6 (diagrama de arquitectura) y 7 (modelo de datos).
- Ensaya con cronómetro: 3:15.

| Tiempo (tu video) | En pantalla | Qué decir |
| --- | --- | --- |
| 0:00 – 0:10 | PDF, página 6: diagrama de arquitectura. | «Gracias, Sebastián. Soy Adriano Chirinos y les explico la arquitectura de SISMO.» |
| 0:10 – 1:00 | Recorre el diagrama de izquierda a derecha y de arriba abajo. | «SISMO es una aplicación web en Java 21 con Spring Boot 3.5, organizada en capas siguiendo el patrón MVC. Cada petición del navegador pasa primero por Spring Security, que valida la sesión, el rol y el token CSRF. Luego un controlador recibe los datos y prepara la vista con Thymeleaf. Los servicios contienen las reglas de negocio y las transacciones, y los repositorios de Spring Data JPA leen y escriben en MySQL 8.4. Todo se ejecuta con Docker Compose: un contenedor para la aplicación y otro para la base de datos, con un volumen que conserva la información.» |
| 1:00 – 1:25 | Señala las cajas de la derecha: UsgsService, API USGS y sismos-csv-1. | «A la derecha están las dos piezas especiales: el hilo sismos-csv-1, que procesa importaciones grandes en segundo plano, y el servicio que consume la API de USGS, el catálogo sísmico de Estados Unidos. Luis las va a demostrar al final.» |
| 1:25 – 2:00 | Página 7: modelo de datos y tabla de tecnologías. | «La base tiene diez tablas. La principal es sismo: pertenece a un distrito del ubigeo oficial, tiene un tipo de alerta, puede vincularse a la estación que lo detectó y acumula reportes de daño y registros de seguimiento. Las reglas importantes también se protegen en la base: códigos únicos, rangos válidos y claves foráneas. Para los gráficos usamos Chart.js y para el mapa Leaflet, ambos servidos desde nuestra propia aplicación por seguridad.» |
| 2:00 – 2:55 | Editor: abre en orden `config`, `model` (archivo `Sismo.java`), `repository`, `service` (archivo `ReportesService.java`) y `web`; luego `src/main/resources/templates` y, al final, `compose.yaml`. | «Así se ve en el código. En config está la seguridad. En model, las entidades JPA, como Sismo, con sus validaciones. En repository, las consultas a la base. En service, la lógica de negocio; por ejemplo, ReportesService calcula los once reportes gráficos. Y en web, los controladores que atienden cada pantalla. Las vistas HTML están en templates, y compose.yaml levanta la aplicación y MySQL con un solo comando.» |
| 2:55 – 3:15 | Vuelve al diagrama del PDF (página 6). | «Separar el sistema en capas nos permitió agregar módulos nuevos sin romper los anteriores, y lo comprobamos con 73 pruebas automatizadas. Ahora Fabrizio les muestra el sistema funcionando.» |

## Parte 3 · Fabrizio Allcca · Demostración funcional

Tramo del video final: **6:00 – 10:15** · Tu video dura **4:15**.  
Antes: Adriano (Arquitectura) · Después: Luis (Seguridad, Hilos, API y Conclusiones).

**Necesitas:** Docker Desktop y el ZIP del proyecto. La aplicación funcionando con los datos de demostración (sección «Preparar la aplicación»).

**Antes de grabar:**

- Antes de grabar, pulsa **Salir**: el video empieza en la pantalla de inicio de sesión.
- Si ya ensayaste el registro, el código `SIS-EXPO-EI-001` existirá: usa `SIS-EXPO-EI-002`.
- Ensaya con cronómetro: 4:15. Es la parte más larga: avanza sin pausas.

| Tiempo (tu video) | En pantalla | Qué decir |
| --- | --- | --- |
| 0:00 – 0:20 | Pantalla de inicio de sesión. Entra con `admin` / `AdminLocal2026!`. | «Gracias, Adriano. Soy Fabrizio Allcca y les muestro el sistema funcionando. Entro como administrador.» |
| 0:20 – 0:50 | Menú **Sismos**: filtra Departamento = Arequipa y busca; ordena por magnitud con el encabezado de la columna; cambia a 10 por página y pasa a la página siguiente. | «En Sismos consultamos el histórico de eventos. Filtro Arequipa, ordeno por magnitud y paso de página: la búsqueda, el orden y la paginación los resuelve la base de datos.» |
| 0:50 – 1:40 | **+ Nuevo reporte**: código `SIS-EXPO-EI-001`, fecha y hora actuales, magnitud `4.6`, profundidad `32`, Lima → Lima → Lima, referencia «Frente a la costa de Lima», latitud `-12.2`, longitud `-77.15`, estación `EST-DEMO-LIM`, alerta Preventiva, canal Llamada. **Guardar**. | «Registro un sismo nuevo: código, fecha y hora, magnitud y profundidad. La ubicación se elige en cascada, departamento, provincia y distrito, con los 1.891 distritos oficiales. Indico las coordenadas, la estación que lo detectó, la alerta y el canal por el que llegó. Al guardar, el sistema valida todos los datos.» |
| 1:40 – 2:05 | En el detalle: **Registrar el primer daño** → sector Vivienda, cantidad `3`, descripción «Tres viviendas con fisuras leves». Guardar. | «Desde el detalle registro la afectación: tres viviendas con fisuras leves.» |
| 2:05 – 2:30 | En el detalle, sección de seguimiento: estado En verificación, nota «Se contactó a la municipalidad para verificar daños». **Registrar seguimiento**. | «Y registro el seguimiento: el evento pasa de Pendiente a En verificación, y queda el historial con el usuario, la fecha y la nota.» |
| 2:30 – 2:50 | Menú **Seguimiento**. | «La bandeja de seguimiento muestra los eventos abiertos, del más antiguo al más reciente, y marca en rojo los atrasados. A la derecha está la actividad reciente, con el cambio que acabamos de hacer.» |
| 2:50 – 3:05 | Menú **Estaciones** → abre `EST-DEMO-LIM`. | «En la ficha de la estación de Lima aparece el sismo que registramos.» |
| 3:05 – 3:25 | Menú **Panel**. Pasa el mouse sobre una barra de un gráfico. | «El panel resume la operación: seis indicadores, cada uno con su explicación, el resumen por estado y tres gráficos.» |
| 3:25 – 3:55 | Menú **Reportes gráficos**: baja por los 11 gráficos. Filtra Departamento = Arequipa → **Actualizar gráficos**. Abre **Ver tabla de datos** en un gráfico y pulsa **PNG**. | «Este módulo responde a la observación de la PA4: once reportes gráficos funcionando con los datos de la base. Si filtro Arequipa, todos se recalculan. Cada gráfico tiene su tabla de datos, se descarga como imagen y los datos se exportan a CSV.» |
| 3:55 – 4:15 | Menú **Mapa**: muestra la leyenda y los triángulos de estaciones; en la lista «Reportes con coordenadas» (derecha) haz clic en `SIS-EXPO-EI-001`: el mapa lo ubica. No pulses «Consultar USGS». | «Por último, el mapa: cada círculo es un sismo y su tamaño crece con la magnitud; los triángulos son las estaciones; y aquí está el sismo que registramos. Le paso la palabra a Luis.» |

## Parte 4 · Luis Armas · Seguridad, Hilos, Consumo de API y Conclusiones

Tramo del video final: **10:15 – 14:15** · Tu video dura **4:00**.  
Antes: Fabrizio (Demostración funcional) · Después: nadie (cierras el video).

**Necesitas:** Docker Desktop y el ZIP del proyecto. La aplicación con los datos de demostración, **sin** `historico_sismos_2023_2024.csv` (se importa en vivo). El informe PDF (para las conclusiones) y conexión a Internet (para la API de USGS).

**Antes de grabar:**

- Si en el ensayo importaste `historico_sismos_2023_2024.csv`, reinicia la base antes de grabar: `docker compose down -v`, luego `docker compose up -d --build`, y vuelve a cargar los seis archivos.
- Antes de grabar, pulsa **Salir**: el video empieza en la pantalla de inicio de sesión.
- Ten el PDF abierto en la página 36 (Conclusiones).
- Ensaya con cronómetro: 4:00.

| Tiempo (tu video) | En pantalla | Qué decir |
| --- | --- | --- |
| 0:00 – 0:25 | **Seguridad.** Pantalla de inicio de sesión. Entra con `lector` / `LectorLocal2026!`. | «Gracias, Fabrizio. Soy Luis Armas y les muestro la seguridad, los hilos y la API. Primero entro como lector, un rol que solo consulta: no aparece el menú Administrar ni los botones para registrar.» |
| 0:25 – 0:40 | En la barra de direcciones escribe `localhost:18086/sismos-ei/usuarios` y pulsa Enter. | «Si intento entrar a la administración de usuarios escribiendo la dirección, el servidor responde acceso denegado. La seguridad no depende solo del menú.» |
| 0:40 – 1:10 | **Salir**. Entra con `admin` / `AdminLocal2026!`. **Administrar → Usuarios → Nueva cuenta**: usuario `analista1`, nombre «Analista de prueba», rol Operador, contraseña `Analista2026!` dos veces. Guardar. Luego **Desactivar** `analista1` y confirma. | «Como administrador registro una cuenta nueva con rol operador; la contraseña se guarda cifrada con BCrypt. Ahora la desactivo.» |
| 1:10 – 1:30 | **Salir**. Intenta entrar con `analista1`: el sistema lo rechaza. Vuelve a entrar con `admin`. | «La cuenta desactivada ya no puede iniciar sesión. Además, todos los formularios llevan token CSRF, solo puede existir un administrador y cada acción queda en la bitácora.» |
| 1:30 – 1:55 | **Hilos.** **Administrar → Importar datos**: tipo «Reportes sísmicos (histórico)», archivo `datos/demo/historico_sismos_2023_2024.csv`. Todavía no pulses el botón. | «Ahora los hilos. ¿Qué proceso los usa? La importación masiva de archivos, como este histórico de 2.400 sismos. ¿Por qué? Porque validar y guardar miles de filas toma tiempo: hecho en la misma petición, el usuario se queda esperando sin saber si avanza o falló.» |
| 1:55 – 2:25 | Pulsa **Importar en segundo plano**. Mientras avanza, abre **Panel** en otra pestaña (Ctrl + clic) y vuelve. | «Al pulsar, la carga pasa al hilo sismos-csv-1, creado con un ThreadPoolExecutor, y la página responde de inmediato. Vemos la barra con la fila, el total, el porcentaje, el tiempo y el nombre del hilo. Mientras tanto, el sistema sigue respondiendo.» |
| 2:25 – 2:45 | Pantalla del trabajo: estado Completado, 2.400 registros nuevos. | «Terminó: 2.400 registros nuevos. Los beneficios: respuesta inmediata, avance visible, las cargas se procesan en orden sin chocar, y se mantiene la misma validación con la regla de todo o nada.» |
| 2:45 – 3:25 | **API.** Menú **Mapa** → **Consultar USGS**. Muestra los puntos naranjas y la lista de eventos externos. | «Por último, la API. Desde nuestro servidor consumimos el servicio FDSN del Servicio Geológico de Estados Unidos, en formato GeoJSON: sismos en Perú y alrededores de magnitud 3,5 o más de los últimos 30 días. La respuesta se guarda 10 minutos en caché, tiene tiempos de espera y, si USGS no responde, mostramos la última respuesta o un aviso sin afectar al resto del sistema. Así contrastamos nuestros reportes internos con un catálogo oficial.» |
| 3:25 – 4:00 | **Conclusiones.** PDF, página 36. | «Para concluir: logramos un MVP integrado donde los diez módulos que pide la guía funcionan juntos, y lo comprobamos con 73 pruebas automatizadas y 14 casos en un navegador real, sin errores. Aprendimos a separar responsabilidades por capas, a usar hilos de forma controlada y a integrar servicios externos tolerando fallas. Gracias por su atención.» |

*Si no hay Internet al consultar USGS, muestra el aviso y explica el respaldo: el resto del sistema sigue funcionando.*

## Recomendaciones

- Ensayar con cronómetro; si un bloque se alarga, recortar la parte del PDF, no la demostración.
- Hablar de lo que se ve en pantalla; no leer las tablas completas del informe.
- Los datos de demostración son sintéticos: decirlo si se pregunta; no presentarlos como sismos reales.
- No mostrar contraseñas reales ni datos personales en el video.
