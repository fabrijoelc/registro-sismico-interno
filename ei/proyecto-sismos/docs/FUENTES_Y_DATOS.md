# Fuentes, alcance y datos de la Evaluación Integral

## 1. Referencia de evaluación

Se revisaron completas las cinco páginas de la guía `EI.pdf` (Desarrollo de Aplicaciones Empresariales Avanzado, periodo 2026-02).

| Página de EI | Requisito verificado |
| --- | --- |
| 1 | Informe escrito ordenado, puntos en el orden solicitado, fuentes en APA, carátula con curso, NRC, título, docente, integrantes y periodo. Integrantes en orden alfabético por apellido paterno, con porcentaje y correo. |
| 2 | Objetivo: aplicación empresarial completa e integrada. MVP funcional de principio a fin con usuarios, eventos sísmicos, ubicaciones y estaciones. |
| 3 | Afectaciones, seguimiento, consulta/búsqueda/paginación, dashboard, visualización geográfica y reportes gráficos. 20 historias o conjunto que cubra el alcance; todos los casos de uso operativos. Seguridad: login, logout, registro, administración y activación de usuarios; al menos tres perfiles. |
| 4 | Cada rol ve solo lo autorizado. Al menos un proceso con hilos explicando qué, por qué y beneficios. Al menos un consumo de API con valor. Calidad del sistema. Video ejecutivo de máximo 15 minutos con estructura definida. |
| 5 | Consumo de API y conclusiones en el video; criterios: proyecto 10 y exposición 10. |

Retroalimentación recibida en la PA4 (18/20): «No se muestran gráficas de reportes en funcionamiento». Se atiende con el módulo de reportes gráficos y su demostración en el video.

Nota: la PA4 usó el periodo 2026-20 (según su guía) y la guía de la EI indica 2026-02. El informe EI usa el periodo de su guía; confirmarlo con el docente si corresponde.

## 2. Archivo original de ubigeos

Archivo proporcionado: `UBIGEOS_2022_1891_distritos.csv`. El nombre identifica el corte 2022; los conteos siguientes describen ese archivo y no se presentan como el padrón territorial vigente de 2026.

La copia incluida en `datos/` conserva los mismos bytes que el archivo recibido. SHA-256 comprobado en ambos:

```text
96c90eab3a76272bdf1d6e2303b6d012d3161b644682f072393102ef72d3b908
```

| Característica | Resultado de la revisión del archivo |
| --- | --- |
| Codificación original | Windows-1252 (CP1252); no es UTF-8. |
| Separador | Punto y coma (`;`). |
| Cabecera | `IDDIST;NOMBDEP;NOMBPROV;NOMBDIST;NOM_CAPITAL (LEGAL);COD_ REG_NAT;REGION NATURAL` |
| Filas tras la cabecera | 1.911 registros CSV: 1.891 distritos, 16 notas legales y 4 filas vacías. |
| Registros territoriales | 1.891 con `IDDIST` no vacío. |
| Códigos | 1.891 únicos, todos de seis dígitos; se conservan como texto con sus ceros iniciales. |
| Unidades departamentales | 25 valores: los 24 departamentos y Callao. |
| Provincias | 196 combinaciones departamento/provincia y 196 prefijos territoriales de cuatro dígitos. |
| Tripletas repetidas | Ninguna combinación departamento/provincia/distrito repetida. |
| Campos vacíos en distritos | Ninguno en los siete campos de los 1.891 registros territoriales. |

### Región natural

| Código del archivo | Región natural | Distritos |
| --- | --- | ---: |
| 1 | COSTA | 372 |
| 2 | SIERRA | 1.200 |
| 3 | SELVA ALTA | 164 |
| 4 | SELVA BAJA | 155 |
| | Total | 1.891 |

No se encontraron códigos duplicados ni códigos territoriales de longitud diferente de seis. El identificador `01` de un departamento no debe confundirse con el identificador distrital `010101`; el segundo conserva también los componentes de provincia y distrito.

### Notas legales y capitales

Las veinte filas sin `IDDIST` no son distritos incompletos: cuatro están vacías y dieciséis contienen notas numeradas `1/` a `16/`, sin valores en las demás columnas territoriales. A su vez, dieciséis registros de distrito tienen capitales con referencias `/1` a `/16`. Por ejemplo, `021207` contiene `SAN JUAN /1`, cuya nota distingue la capital legal de la capital de hecho.

La importación debe conservar el vínculo de cada nota con su distrito, separar la marca de la capital para presentarla de forma legible y evitar crear distritos ficticios a partir de esas notas. La interfaz puede informar por separado 1.891 distritos, 16 notas y 4 filas vacías. El cumplimiento del 100 % se comprueba con los 1.891 códigos territoriales únicos, no insertando 1.911 supuestos distritos.

Las diferencias entre capital legal y de hecho se conservan como información del archivo; no se corrigen con datos inventados. Las observaciones y códigos originales pueden contrastarse con la copia de `datos/` y su SHA-256.

## 3. Fuentes técnicas oficiales consultadas

Se consultaron las ramas de documentación correspondientes a Spring Security 6.5 y Spring Data JPA 3.5. La documentación puede mostrar una revisión de mantenimiento posterior a la dependencia concreta del proyecto; no debe confundirse esa versión publicada de la documentación con la versión instalada, que se verifica en `pom.xml` y el árbol de dependencias.

| Fuente primaria | Aplicación al MVP |
| --- | --- |
| [Spring Security 6.5: Form Login](https://docs.spring.io/spring-security/reference/6.5/servlet/authentication/passwords/form.html) | Formulario propio de login, POST `/login`, parámetros `username`/`password` y redirección de recursos protegidos para visitantes sin sesión. |
| [Spring Security 6.5: Password Storage](https://docs.spring.io/spring-security/reference/6.5/features/authentication/password-storage.html) | PasswordEncoder y almacenamiento mediante hash adaptativo, como BCrypt. El hash es unidireccional: no es cifrado reversible ni texto plano. |
| [Spring Security 6.5: Authorize HttpServletRequests](https://docs.spring.io/spring-security/reference/6.5/servlet/authorization/authorize-http-requests.html) | Reglas de autorización de rutas, `authenticated()` y `hasRole()`. Las comprobaciones de rol del servidor son distintas de ocultar botones en una vista. |
| [Spring Security 6.5: CSRF](https://docs.spring.io/spring-security/reference/6.5/servlet/exploits/csrf.html) | Protección por defecto de métodos como POST y participación de Thymeleaf en formularios con token. Un rechazo por CSRF no equivale a demostrar un rechazo por rol. |
| [Spring Data JPA 3.5: Defining Query Methods](https://docs.spring.io/spring-data/jpa/reference/3.5/repositories/query-methods-details.html) | `Pageable`, `Page` y `Sort` para tamaño, navegación, conteos y ordenamiento de consultas. |
| [Spring Data JPA 3.5: JPA Query Methods](https://docs.spring.io/spring-data/jpa/reference/3.5/jpa/query-methods.html) | Consultas declaradas/derivadas, parámetros y operaciones de persistencia. |
| [USGS: Earthquake Magnitude, Energy Release, and Shaking Intensity](https://www.usgs.gov/programs/earthquake-hazards/earthquake-magnitude-energy-release-and-shaking-intensity) | Distinción entre magnitud del evento e intensidad de la sacudida. La magnitud del registro no constituye por sí sola una medición de daños ni una declaración de emergencia. |

## 4. Definiciones de indicadores

Los indicadores operativos, umbrales y decisiones de apoyo son definidos por el equipo a partir de las tablas de la aplicación. No se atribuyen a una norma oficial. Sus fórmulas deben coincidir con `DashboardService` y los filtros visibles de periodo por fecha del evento, departamento y tipo de alerta.

| Indicador de referencia | Qué mide y cómo se calcula | Fuente de datos | Decisión que puede apoyar |
| --- | --- | --- | --- |
| Sismos registrados | Conteo de sismos activos dentro de los filtros seleccionados. | `sismo`, unido a `ubigeo` y `tipo_alerta`. | Dimensionar la carga de registro y revisión de un periodo o zona. |
| Tasa de verificación | Sismos marcados `VERIFICADO` divididos entre sismos activos filtrados, por 100. Sin registros, mostrar cero o «sin datos» según la interfaz. | Campo `estado` de `sismo`. | Revisar la proporción de reportes que el equipo marcó como verificados. No acredita una validación independiente del dato. |
| Pendientes atrasados | Conteo de sismos en estado `PENDIENTE` cuya fecha del evento supera el umbral configurado respecto de la hora actual de Lima. El umbral de demostración es 24 horas. | `sismo.estado`, `sismo.fecha_hora` y configuración del umbral. | Priorizar eventos antiguos todavía pendientes; se aclara que la antigüedad se mide desde el evento, no desde la creación del registro. |
| Magnitud máxima | Máxima magnitud registrada entre los sismos activos filtrados; sin eventos no existe un máximo observado. | `sismo.magnitud`. | Identificar el evento de mayor magnitud reportada para su consulta y coordinación de revisión, sin inferir automáticamente daños o alertas oficiales. |

Si se presentan indicadores adicionales, se diferencia el conteo de una proporción. Por ejemplo, «sismos con daños» puede mostrar `COUNT(DISTINCT sismo_id)` y, por separado, su porcentaje respecto del total de eventos filtrados. Las cantidades de viviendas, personas y otros bienes no deben sumarse como una misma unidad.

## 5. Referencias para el informe

- Instituto San Ignacio de Loyola. (2026). *Proceso de aprendizaje 4: Desarrollo de Aplicaciones Empresariales Avanzado, 2026-20* [Guía de evaluación facilitada en el curso].
- Archivo facilitado en el curso. (2022, según nombre del archivo). *UBIGEOS_2022_1891_distritos.csv* [Conjunto de datos]. Se conserva el original y su huella SHA-256; no se atribuye aquí una autoría institucional no verificada en el contenido recibido.
- Spring. (s. f.). *Form Login*. Spring Security 6.5. https://docs.spring.io/spring-security/reference/6.5/servlet/authentication/passwords/form.html
- Spring. (s. f.). *Password Storage*. Spring Security 6.5. https://docs.spring.io/spring-security/reference/6.5/features/authentication/password-storage.html
- Spring. (s. f.). *Authorize HttpServletRequests*. Spring Security 6.5. https://docs.spring.io/spring-security/reference/6.5/servlet/authorization/authorize-http-requests.html
- Spring. (s. f.). *Cross Site Request Forgery (CSRF)*. Spring Security 6.5. https://docs.spring.io/spring-security/reference/6.5/servlet/exploits/csrf.html
- Spring. (s. f.). *Defining Query Methods*. Spring Data JPA 3.5. https://docs.spring.io/spring-data/jpa/reference/3.5/repositories/query-methods-details.html
- Spring. (s. f.). *JPA Query Methods*. Spring Data JPA 3.5. https://docs.spring.io/spring-data/jpa/reference/3.5/jpa/query-methods.html
- U.S. Geological Survey. (s. f.). *Earthquake Magnitude, Energy Release, and Shaking Intensity*. https://www.usgs.gov/programs/earthquake-hazards/earthquake-magnitude-energy-release-and-shaking-intensity

Fecha de revisión de la guía, el archivo y las fuentes web: 27 de noviembre de 2026. Los resultados de ejecución y capturas del MVP deben consultarse en sus evidencias; una referencia documental no sustituye una prueba ejecutada.

## Datos de demostración

`datos/demo/` contiene datos **sintéticos** generados con `scripts/generar_datos_demo.py` (semilla fija 3703): 15 estaciones (`EST-DEMO-*`), 720 eventos 2025-2026 y 2.400 eventos 2023-2024 (`SIS-HIS-*`) y 34 reportes de daño. Imitan la geografía sísmica del Perú (subducción costera, sismos intermedios en la sierra y profundos en Ucayali y Madre de Dios), pero no son registros reales ni estadísticas oficiales; cada fila lo indica en sus observaciones.
