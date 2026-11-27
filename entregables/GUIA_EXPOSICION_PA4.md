# Exposición PA4 · Grupo 8 · NRC 3703

Duración orientativa: **11 minutos**. Sebastián y Adriano muestran el informe; Fabrizio y Luis muestran la aplicación. No es necesario PPT ni Figma. Todos deben participar en un video nuevo.

Guía correspondiente al informe ampliado de **37 páginas**. Las páginas 22–24 amplían reglas, trazabilidad y conclusiones como apoyo; el anexo de historias empieza en la página 26 y no necesita leerse durante el video.

| Integrante | Qué muestra | Qué explica | Tiempo |
| --- | --- | --- | --- |
| Sebastián | PDF: páginas 1–5 | Objetivo, alcance, backlog, priorización y pendientes reales. | 0:00–2:00 |
| Adriano | PDF: páginas 6–13; pruebas 16–19 como apoyo | MVC/servicios/JPA, seguridad, carga y definición de indicadores. No leer todas las tablas. | 2:00–4:30 |
| Fabrizio | Aplicación: acceso, carga, ubigeos y reporte | Login real, 1.891 distritos, páginas/tamaño/orden y selección territorial al registrar un reporte. | 4:30–7:30 |
| Luis | Aplicación: daño, permisos y panel | Validación y guardado de daño, denegación por rol, filtros, dos gráficos e indicadores; cierre. | 7:30–11:00 |

## Preparación antes de grabar

1. Ejecutar `docker compose up -d --build` y abrir http://localhost:18085/sismos-pa4/login.
2. Comprobar las tres cuentas locales del README. No usar claves personales ni abrir el servicio a Internet con estas claves de ejemplo.
3. Cargar ubigeos, alertas y tipos de daño desde `datos/`. Si ya están, la recarga mostrará existentes: explicarlo como control de duplicados, no afirmar que son nuevos.
4. Preparar un reporte sintético compartido para el ensayo. Ejemplo: `SIS-EXPO-PA4-001`, 20/11/2026 18:00, Lima/Lima/Lima (150101), magnitud 4.2, profundidad 30, referencia “Registro de ensayo del grupo”, canal llamada y pendiente. Usar un código libre si ya existe.
5. Para que se vea el panel, usar “Todo el periodo” o un intervalo que incluya los ejemplos. No alterar la fecha del sistema.
6. Si graban en computadoras distintas, sus bases son independientes: preparar el mismo ejemplo en ambas. No afirmar sincronización entre equipos.

## Sebastián: introducción e informe

“Presentamos la versión integrada de SISMO. El problema es que recibir información dispersa dificulta localizar un reporte, conocer su estado y relacionarlo con una afectación. El sistema centraliza el evento, su ubicación y los daños reportados.

La PA4 conserva el avance anterior y añade acceso seguro, carga territorial completa y seguimiento mediante indicadores. El backlog separa las historias terminadas del MVP y las mejoras futuras. No hemos eliminado pendientes para aparentar que todo el producto está cerrado.

Priorizamos primero la consistencia del registro y los catálogos; luego la seguridad, la carga completa y la consulta. Mostramos los cambios respecto a PA3 y la relación entre cada funcionalidad y sus pruebas. Las mejoras futuras quedan identificadas fuera del alcance entregado.”

## Adriano: decisiones técnicas

“La aplicación usa Spring Boot. Los controladores atienden la navegación, los servicios concentran reglas y transacciones, y los repositorios JPA acceden a MySQL. Los formularios validan campos y el servicio vuelve a comprobar unicidad y referencias activas.

Spring Security gestiona el login. Las claves se almacenan mediante BCrypt y existe un único administrador. El operador registra y edita reportes y daños; el lector consulta. Las rutas y servicios verifican permisos aunque alguien escriba una dirección manualmente.

El archivo del curso contiene 1.891 distritos del corte 2022. Se conserva sin modificar, con sus ceros iniciales y notas legales. El importador reconoce Windows-1252 y punto y coma, controla duplicados y revierte toda la carga si hay un error.

El panel trabaja con datos persistidos y reportes activos. Cada KPI documenta su fórmula y propósito. Los filtros usan fecha del evento. Magnitud no equivale a daño, y ‘verificado’ significa un estado interno, no una certificación oficial.”

## Fabrizio: recorrido práctico de unos tres minutos

**0:00–0:25 · Acceso.** En una ventana sin sesión, abrir `/panel`: debe ir al login. Ingresar como administrador.

“Sin una sesión no se puede entrar al módulo interno. Este acceso utiliza Spring Security, no una pantalla decorativa. Voy a ingresar con la cuenta de demostración del administrador.”

**0:25–1:10 · Ingesta.** Abrir Importar y mostrar el resultado o recargar el CSV original seleccionado como UBIGEO.

“Esta es la carga del archivo entregado por el curso. Son 1.891 distritos; las notas legales y filas vacías se identifican aparte. El sistema conserva el archivo original y registra cantidades, usuario y huella del archivo. Si lo cargo de nuevo, no duplica los distritos. No estamos afirmando que este corte 2022 incluya todas las modificaciones territoriales posteriores.”

**1:10–1:50 · Catálogo.** Ir a Ubigeos, pasar a la página siguiente, cambiar tamaño de 25 a 10 y pulsar un encabezado ordenable.

“No se muestran los 1.891 registros en una sola tabla. Puedo moverme por páginas, elegir la cantidad visible y ordenar, conservando los filtros. Los códigos mantienen los ceros iniciales porque son identificadores textuales, no cantidades.”

**1:50–3:00 · Nuevo reporte.** Ir a Reportes/Nuevo. Completar el ejemplo preparado; elegir departamento, provincia y distrito y guardar. Dejar visible el detalle para Luis.

“Al seleccionar un departamento, se cargan sus provincias; después sus distritos. Así se evita combinar territorios que no corresponden. Registro un evento sintético y la alerta interna que corresponde al ejemplo. El servidor valida datos y referencias antes de guardar. El detalle reúne el evento y la sección de daños. Luis continuará con esta parte para mostrar validaciones, permisos y el panel.”

## Luis: daño, permisos y panel

1. Entrar como operador y localizar el reporte del ejemplo.
2. Abrir Registrar daño: elegir Vivienda, ingresar cantidad **0** y guardar. Mostrar el error sin persistir.
3. Corregir a **3**, descripción “Tres viviendas con grietas reportadas en el ensayo”, guardar y consultar el detalle.
4. Abrir `/importaciones` como operador: mostrar el 403. Explicar que es denegación por rol en un GET, no por token CSRF faltante.
5. Ir a Panel; elegir todo el periodo y Lima. Mostrar los KPI y ambos gráficos. Explicar dos fórmulas y cómo el filtro cambia los resultados.
6. Cerrar: “La versión integra registro, datos territoriales, daños, seguridad y seguimiento. Se conserva un backlog de mejoras futuras. El código, las instrucciones y las pruebas se entregan junto al informe.”

No leer contraseñas en voz alta, ni presentar datos sintéticos como sismos o daños oficialmente confirmados. Confirmar que las capturas de las pruebas coinciden con la versión de la grabación.
