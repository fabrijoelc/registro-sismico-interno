# SISMO · Registro interno de reportes

PA4 · Grupo 8 · NRC 3703 · ISIL · 2026-20.

Aplicación Java 21 y Spring Boot que continúa la PA3: reportes sísmicos, daños asociados, catálogos, seguridad real, datos territoriales y un panel de seguimiento. Los registros de ensayo son sintéticos; este sistema no publica alertas oficiales.

## Empezar y ensayar

1. Instalar y abrir Docker Desktop con contenedores Linux.
2. Extraer el ZIP completo y abrir una terminal en la carpeta de `compose.yaml`.
3. Ejecutar:

```powershell
docker compose up -d --build
```

4. Abrir [SISMO](http://localhost:18085/sismos-pa4/login).
5. Ingresar como administrador. En **Importar**, cargar los originales de `datos/`: ubigeos, tipos de alerta y tipos de daño, seleccionando el tipo correcto.
6. Comprobar **1.891 distritos, 25 unidades departamentales y 196 provincias**, además de 4 alertas y 7 tipos de daño.
7. Crear un reporte seleccionando departamento, provincia y distrito. Registrar un daño desde su detalle y consultar el panel.
8. Ensayar con [la guía del grupo](docs/GUIA_EXPOSICION.md).

La primera compilación descarga dependencias y ejecuta las pruebas. Consultar `docker compose logs web --tail 60` si aún inicia. Los catálogos no se cargan ocultamente al arrancar: la importación es parte de la demostración.

## Cuentas locales para la demostración

| Usuario | Contraseña de ejemplo | Permisos |
| --- | --- | --- |
| admin | AdminLocal2026! | Único administrador: importaciones, usuarios, bitácora, maestros, bajas y restauraciones; también operaciones. |
| operador | OperadorLocal2026! | Consultar, crear y editar reportes; registrar daños. No administra cuentas, cargas ni bajas. |
| lector | LectorLocal2026! | Consultar el panel, reportes y catálogos. No puede escribir. |

Son **credenciales locales de ejemplo**, no cuentas personales. Cambiarlas antes de exponer el servicio a una red. Copiar `.env.example` a `.env` y ajustar variables si se desea personalizarlas; `.env` no se versiona. La base almacena hashes BCrypt mediante PasswordEncoder, nunca la contraseña en texto claro.

La inicialización no cambia las claves de usuarios que ya existen: editar una variable no restablece una clave persistida. No hay formulario para crear otro ADMIN; la base también impone su unicidad.

## Qué cambia respecto a PA3

- Login y cierre de sesión con Spring Security, CSRF y autorización en rutas y servicios.
- Tres perfiles efectivos: ADMIN, OPERADOR y LECTOR; administración de cuentas no administradoras.
- Ubigeo distrital del archivo del curso, conservando códigos textuales y notas legales.
- Selección territorial dependiente departamento/provincia/distrito.
- Panel con seis indicadores, serie temporal, distribución departamental, resumen de revisión y filtros.
- Listados paginados, tamaño configurable y ordenamiento; CSV de reportes.
- Archivo de bajas, restauración, historial de importaciones y bitácora de acciones.

El backlog preserva las historias y sus criterios anteriores. Se distinguen el MVP entregado y las mejoras futuras: una función parcial no convierte automáticamente una historia en terminada.

## Archivo territorial original

`datos/UBIGEOS_2022_1891_distritos.csv` conserva los bytes recibidos:

- Codificación Windows-1252 (CP1252), separador punto y coma.
- 1.891 distritos válidos, 16 notas legales y 4 registros vacíos.
- Códigos como `010101` se guardan como texto, sin perder ceros.
- Las notas legales se conservan como información vinculada, no como distritos.
- El corte corresponde a **2022**, no se afirma que represente el padrón vigente de 2026.

La recarga idéntica omite registros existentes. Un conflicto o dato inválido revierte el archivo completo. El historial conserva usuario, cantidades, codificación y SHA-256.

SHA-256 del archivo original:
`96c90eab3a76272bdf1d6e2303b6d012d3161b644682f072393102ef72d3b908`.

## Comprobar seguridad

| Situación | Comprobación | Resultado |
| --- | --- | --- |
| Sin sesión | Abrir /panel | Redirige al login. |
| Administrador autenticado | Abrir /importaciones | Acceso autorizado. |
| Operador autenticado | Abrir /importaciones | HTTP 403. |
| Lector autenticado | Intentar formulario de alta | HTTP 403. |

La ocultación de botones no es la única protección. Los endpoints y servicios verifican roles. Los POST requieren token CSRF; un 403 por token ausente, por sí solo, no demuestra denegación por rol.

## Panel y decisiones

Filtros de periodo, departamento y alerta se aplican a reportes activos por **fecha del evento**, no por fecha de creación. Los seis KPI explican qué miden, cálculo, fuente y decisión: reportes, porcentaje marcado verificado, pendientes de más de 24 horas, magnitud máxima, alertas prioritarias y eventos con daños reportados.

Magnitud no equivale a intensidad ni confirma daños. “Verificado” es un estado interno ingresado por el usuario. Las cantidades de daños con unidades distintas no se suman entre sí. Los gráficos y resúmenes provienen de la base, no de valores simulados en HTML.

## Persistencia y ejecución

MySQL 8.4 usa la base `sismos_pa4`, volumen `datos_sismos_pa4` y puerto local `13310`. La web usa `18085`; no reemplaza las bases PA2/PA3 ni migra automáticamente sus registros históricos.

```powershell
docker compose stop
docker compose start
```

No ejecutar `docker compose down -v` si se desea conservar la información. Para actualizar código, conservar primero los cambios locales y luego reconstruir con `docker compose up -d --build`.

Alternativa: Java 21, Maven y MySQL disponibles. Configurar `DB_URL`, `DB_USER`, `DB_PASSWORD`, `ADMIN_PASSWORD` y, opcionalmente, cuentas de ensayo; ejecutar `mvn verify` y `java -jar bin/sismos-pa4.jar`. El JAR contiene servidor embebido; no necesita Tomcat externo.

## Estructura y pruebas

| Ruta | Contenido |
| --- | --- |
| src/main/java | Configuración, controladores, formularios, servicios, entidades y repositorios. |
| src/main/resources | Vistas Thymeleaf, CSS/JS, configuración y esquema. |
| src/test | Pruebas de reglas, importación, panel y seguridad. |
| datos | CSV originales del curso. |
| database | Esquema relacional de referencia. |
| docs | Backlog, rúbrica, guía de ensayo y fuentes. |
| evidencias | Capturas y resultados reales de comprobación. |
| scripts | Prueba de navegador reproducible. |
| bin | JAR ejecutable de la misma versión. |

`mvn verify` usa una base H2 aislada para pruebas automatizadas. La comprobación de navegador usa la aplicación real y MySQL; su script requiere Node.js y Playwright, y crea datos sintéticos de ensayo. No ejecutarlo sobre una base de producción.

## Entrega

1. Informe PA4 con backlog, arquitectura, seguridad, KPI y pruebas ejecutadas.
2. ZIP con código, datos originales, esquema, pruebas, evidencias y JAR.
3. **Video nuevo de PA4 de 8 a 12 minutos con los cuatro integrantes**.

El video PA3 es un antecedente y no sustituye la demostración PA4. No se necesita concatenar informes anteriores. Figma y PPT no son entregables exigidos en la guía PA4; el recorrido debe mostrar la aplicación funcionando.
