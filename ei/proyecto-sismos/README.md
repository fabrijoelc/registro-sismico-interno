# SISMO | Evaluación Integral

Sistema de Seguimiento y Gestión de Sismos del Perú. Grupo 8 · NRC 3703 · ISIL · Desarrollo de Aplicaciones Empresariales Avanzado · 2026-02.

MVP integrado sobre la PA4: gestión de usuarios (3 roles), eventos sísmicos, ubicaciones (1.891 distritos), estaciones de monitoreo, afectaciones, seguimiento con bandeja, búsqueda y paginación, panel de indicadores, mapa con el catálogo USGS, **11 reportes gráficos** y **importación masiva en un hilo dedicado con barra de progreso**.

## Iniciar

Con Docker Desktop iniciado (contenedores Linux), en la carpeta que contiene `compose.yaml`:

```powershell
docker compose up -d --build
```

Abrir [SISMO](http://localhost:18086/sismos-ei/login). La primera compilación descarga dependencias y ejecuta Maven. Si todavía inicia: `docker compose logs web --tail 50`.

| Cuenta local | Contraseña de ejemplo | Alcance |
| --- | --- | --- |
| admin | AdminLocal2026! | Todo: estaciones, maestros, importaciones, usuarios, archivo y bitácora. |
| operador | OperadorLocal2026! | Registrar y editar sismos, reportar daños y registrar seguimiento. |
| lector | LectorLocal2026! | Consulta: panel, sismos, seguimiento, estaciones, mapa y reportes gráficos. |

Son credenciales de ensayo local. Para cambiarlas, copiar `.env.example` a `.env` antes de crear la base. Ambos puertos quedan en loopback (web 18086, MySQL 13311).

## Preparar datos (orden recomendado)

En **Administrar → Importar datos**, elegir el tipo y el archivo de `datos/`:

1. `UBIGEOS_2022_1891_distritos.csv` → Ubigeos (1.891 distritos, 16 notas legales; CP1252 original).
2. `tipo_alerta.csv` → Tipos de alerta. 3. `tipo_dano.csv` → Tipos de daño.
4. `demo/estaciones_demo.csv` → Estaciones de monitoreo (15).
5. `demo/historico_sismos_2025_2026.csv` → Reportes sísmicos (720 eventos con estación).
6. `demo/danos_demo.csv` → Reportes de daño (34).
7. Para demostrar hilos: `demo/historico_sismos_2023_2024.csv` (2.400 eventos) con **Importar en segundo plano**.

Los datos de `datos/demo/` son **sintéticos** (se regeneran con `python scripts/generar_datos_demo.py`, semilla fija) y lo indican en sus observaciones. Toda recarga idéntica es idempotente; un error cancela el archivo completo.

## Módulos

| Menú | Qué ofrece |
| --- | --- |
| Panel | 6 indicadores explicados, resumen por estado y 3 gráficos; filtros de periodo, departamento y alerta. |
| Sismos | Búsqueda, filtros, orden y paginación; alta y edición con ubigeo en cascada y estación; detalle con daños y seguimiento. |
| Seguimiento | Bandeja de eventos abiertos (pendiente / en verificación), atrasados y actividad reciente. |
| Estaciones | Catálogo con coordenadas, ficha con sismos vinculados, importación CSV. |
| Mapa | Sismos por magnitud, estaciones y consulta al catálogo USGS (FDSN, GeoJSON). |
| Reportes gráficos | 11 gráficos Chart.js filtrables, con lectura, tabla, PNG, CSV e impresión. |
| Administrar | Importaciones (normal y en segundo plano), usuarios, catálogos, archivo y bitácora. |

## Hilos y API

- **Hilos:** `ImportacionEnSegundoPlano` usa un `ThreadPoolExecutor` de un hilo (`sismos-csv-1`) con cola de 4 cargas. El hilo HTTP responde de inmediato; la página del trabajo consulta `/estado` cada 500 ms y muestra fila, total, porcentaje, tiempo e hilo. Misma validación y transacción que la carga normal.
- **API externa:** `UsgsService` consulta `earthquake.usgs.gov/fdsnws/event/1/query` desde el servidor (Perú y alrededores, M ≥ 3,5, 30 días). Caché de 10 min, tiempos de espera de 3 s / 5 s, respaldo de hasta 24 h. No envía datos internos.

## Tecnología y seguridad

Java 21, Spring Boot 3.5.7, Thymeleaf, Spring Data JPA, Spring Security, MySQL 8.4, Chart.js 4.4.4 y Leaflet 1.9.4 (ambos locales). BCrypt, CSRF, CSP sin scripts externos ni en línea, administrador único garantizado por la base, cuentas desactivables con cierre de sesión inmediato y bitácora.

## Verificación y material

- `mvn verify`: 73 pruebas sobre H2 aislada.
- `node scripts/prueba-navegador.cjs`: 14 casos en Chromium (Playwright) contra la app y MySQL; resultado en `evidencias/pruebas-web-ei.json`.
- [Alcance, backlog y casos de uso](docs/ALCANCE_EI.md) · [Backlog](docs/BACKLOG.md) · [Guion de exposición](docs/GUIA_EXPOSICION.md) · [Rúbrica](docs/RUBRICA.md) · [Mapa y USGS](docs/MAPA_USGS.md) · [Fuentes y datos](docs/FUENTES_Y_DATOS.md).
- El ZIP incluye `bin/sismos-ei.jar` (Java 21; configurar `DB_URL`, `DB_USER`, `DB_PASSWORD` y cuentas; ruta `/sismos-ei`).
