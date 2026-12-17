# Alcance y trazabilidad de la Evaluación Integral

62 historias acumuladas. 29 se terminaron hasta la PA4; la EI incorpora 14 nuevas (HU49-HU62) y cierra 2 pendientes de la PA4 (HU17 y HU31). Total terminado: 45. Quedan 17 en el backlog futuro.

## Casos de uso del MVP

| ID | Recorrido | Perfil | Historias | Caso ejecutado |
| --- | --- | --- | --- | --- |
| CU01 | Acceso y cierre de sesión | Los tres perfiles | HU45 | TC04 |
| CU02 | Administrar cuentas y su estado | Administrador | HU33, HU35 | TC04 |
| CU03 | Cargar y consultar maestros y ubicaciones | Administrador / consulta autorizada | HU41, HU47, HU48 | TC05, TC06 |
| CU04 | Registrar, editar y consultar un sismo | Operador, administrador | HU01-10, HU26, HU39, HU42 | TC01 |
| CU05 | Registrar y consultar afectaciones | Operador, administrador / consulta autorizada | HU43-44 | TC02 |
| CU06 | Archivar y restaurar un sismo | Administrador | HU05, HU28-29, HU36 | TC03 |
| CU07 | Consultar panel e indicadores | Los tres perfiles | HU25, HU30, HU32, HU46 | TC07 |
| CU08 | Administrar estaciones y vincular una al sismo | Administrador, operador | HU49-50 | TC08 |
| CU09 | Gestionar el seguimiento de eventos | Operador, administrador / consulta autorizada | HU17, HU51-52, HU60 | TC09, TC13 |
| CU10 | Importar en segundo plano y seguir su avance | Administrador | HU55-56, HU59, HU61 | TC10, TC14 |
| CU11 | Consultar mapa, estaciones y catálogo USGS | Los tres perfiles | HU53-54, HU62 | TC11 |
| CU12 | Analizar y exportar reportes gráficos | Los tres perfiles | HU31, HU57-58 | TC12 |

## Historias incorporadas o cerradas en la EI

### HU17 · Ver solo reportes pendientes

Como Verificador, quiero ver solo reportes pendientes para organizar mi cola de revisión.

- CA1. La vista de pendientes excluye reportes verificados y descartados.
- CA2. Cada elemento permite abrir su detalle para comenzar la revisión.
- Evidencia. TC13. Cubierta por la bandeja de seguimiento (HU60): la vista excluye verificados y descartados y abre el detalle.

### HU31 · Consultar la actividad diaria de reportes

Como Supervisor, quiero consultar la actividad diaria de reportes para dar seguimiento a la recepción.

- CA1. La vista muestra el número de reportes creados por día del periodo elegido.
- CA2. Los días sin reportes aparecen con valor cero dentro del rango.
- Evidencia. TC12. Cubierta por el gráfico «Actividad diaria de registro»: usa fecha_registro y completa con cero los días sin reportes.

### HU49 · Administrar estaciones de monitoreo

Como Administrador, quiero mantener un catálogo de estaciones con ubicación y coordenadas.

- CA1. Alta y edición validan código único, nombre, distrito activo y coordenadas.
- CA2. El administrador cambia el estado y la consulta conserva el vínculo histórico.
- Evidencia. TC08

### HU50 · Vincular una estación a un sismo

Como Operador, quiero identificar en el reporte la estación asociada al registro.

- CA1. El formulario permite elegir una estación activa o continuar sin una.
- CA2. La asociación se guarda y se consulta desde el detalle del sismo.
- Evidencia. TC08

### HU51 · Actualizar el seguimiento de un sismo

Como Operador, quiero registrar la decisión de revisión y su explicación.

- CA1. Un seguimiento válido guarda estado y nota en una transacción.
- CA2. El historial conserva autor, momento y estados del cambio.
- Evidencia. TC09

### HU52 · Consultar el historial de seguimiento

Como Lector, quiero revisar la secuencia de notas y decisiones de un evento.

- CA1. El detalle presenta el historial vinculado al sismo seleccionado.
- CA2. El lector consulta, y el servidor deniega el intento de escritura.
- Evidencia. TC09

### HU53 · Visualizar sismos en el mapa

Como Lector, quiero ubicar reportes activos a partir de sus coordenadas persistidas.

- CA1. El mapa representa puntos con coordenadas del evento y distingue la fuente.
- CA2. Un reporte interno puede abrirse desde su punto o listado relacionado.
- Evidencia. TC11

### HU54 · Consultar el catálogo sísmico externo

Como Lector, quiero contrastar los registros internos con referencias de la región.

- CA1. El servidor consulta el catálogo USGS y muestra su resultado y origen.
- CA2. La capa interna permanece disponible ante fallas del servicio externo.
- Evidencia. TC11

### HU55 · Procesar una carga en segundo plano

Como Administrador, quiero navegar mientras un hilo dedicado valida y procesa mi archivo.

- CA1. El envío regresa al seguimiento del trabajo y el procesamiento ocurre en otro hilo.
- CA2. El resultado respeta los mismos controles y la transacción de importación.
- Evidencia. TC10

### HU56 · Consultar el estado de mi importación

Como Administrador, quiero ver el resultado de una carga asíncrona y corregir errores.

- CA1. El seguimiento informa estado de cola, ejecución, finalización o rechazo.
- CA2. La carga aceptada aparece en el historial persistente con su responsable.
- Evidencia. TC10

### HU57 · Consultar reportes gráficos filtrables

Como Supervisor, quiero analizar los sismos con gráficos de evolución, estado, territorio, magnitud, profundidad, alerta, daños, estación y canal.

- CA1. Once gráficos se calculan con los mismos filtros de periodo, departamento y alerta, y coinciden con MySQL.
- CA2. Cada gráfico incluye lectura breve, tabla de datos y, donde aplica, enlace al listado filtrado.
- Evidencia. TC12

### HU58 · Exportar los reportes gráficos

Como Supervisor, quiero llevar los gráficos y sus datos a un informe o presentación.

- CA1. Cada gráfico se descarga como PNG y el conjunto de datos como CSV seguro con BOM UTF-8.
- CA2. La página se imprime o guarda como PDF desde el navegador y la exportación queda en la bitácora.
- Evidencia. TC12

### HU59 · Ver el avance de una importación

Como Administrador, quiero saber cuántas filas lleva procesadas una carga que se ejecuta en segundo plano.

- CA1. La página del trabajo muestra fila actual, total, porcentaje, tiempo e hilo de ejecución.
- CA2. Al terminar, la barra llega a 100 % y se presenta el resultado de la carga.
- Evidencia. TC10

### HU60 · Organizar la bandeja de seguimiento

Como Verificador, quiero ver en una sola cola los sismos pendientes y en verificación, del más antiguo al más reciente.

- CA1. La bandeja excluye verificados y descartados y marca los pendientes atrasados.
- CA2. Muestra la actividad reciente y cada evento abre su registro de seguimiento.
- Evidencia. TC13

### HU61 · Importar estaciones desde CSV

Como Administrador, quiero cargar el catálogo de estaciones de monitoreo desde un archivo.

- CA1. Se validan código, ubigeo activo, coordenadas y estado; una fila inválida cancela el archivo.
- CA2. La recarga del mismo archivo no duplica estaciones.
- Evidencia. TC14

### HU62 · Ver las estaciones en el mapa

Como Lector, quiero ubicar las estaciones activas junto a los sismos registrados.

- CA1. El mapa dibuja cada estación activa con un símbolo distinto al de los eventos y una leyenda.
- CA2. La capa se puede ocultar y cada estación abre su ficha.
- Evidencia. TC11

## Backlog acumulado

| ID | Historia | Estado | Origen |
| --- | --- | --- | --- |
| HU01 | Registrar un reporte sísmico inicial | Terminado | PA1/PA2 conservada |
| HU02 | Consultar la lista de reportes activos | Terminado | PA1/PA2 conservada |
| HU03 | Ver el detalle de un reporte | Terminado | PA1/PA2 conservada |
| HU04 | Corregir la información de un reporte | Terminado | PA1/PA2 conservada |
| HU05 | Dar de baja un reporte tras confirmarlo | Terminado | PA1/PA2 conservada |
| HU06 | Buscar reportes por código | Terminado | PA1/PA2 conservada |
| HU07 | Filtrar los reportes por estado | Terminado | PA1/PA2 conservada |
| HU08 | Actualizar el estado de un reporte | Terminado | PA1/PA2 conservada |
| HU09 | Registrar el canal de recepción del reporte | Terminado | PA1/PA2 conservada |
| HU10 | Clasificar la región del reporte | Terminado | PA1/PA2 conservada |
| HU11 | Adjuntar una imagen de respaldo | Pendiente | PA1/PA2 conservada |
| HU12 | Marcar un reporte como urgente | Pendiente | PA1/PA2 conservada |
| HU13 | Asignarme un reporte pendiente | Pendiente | PA1/PA2 conservada |
| HU14 | Dejar una nota interna de revisión | Pendiente | PA1/PA2 conservada |
| HU15 | Recibir aviso cuando un reporte se verifica | Pendiente | PA1/PA2 conservada |
| HU16 | Comparar el reporte con su documento de origen | Pendiente | PA1/PA2 conservada |
| HU17 | Ver solo reportes pendientes | Terminado | PA1/PA2 conservada |
| HU18 | Iniciar una revisión asignada | Pendiente | PA1/PA2 conservada |
| HU19 | Cerrar una revisión con respaldo | Pendiente | PA1/PA2 conservada |
| HU20 | Descartar un reporte con motivo | Pendiente | PA1/PA2 conservada |
| HU21 | Registrar la razón de una corrección | Pendiente | PA1/PA2 conservada |
| HU22 | Comparar un reporte con otros de fecha cercana | Pendiente | PA1/PA2 conservada |
| HU23 | Ver el historial de cambios de un reporte | Pendiente | PA1/PA2 conservada |
| HU24 | Señalar un reporte que requiere datos adicionales | Pendiente | PA1/PA2 conservada |
| HU25 | Ver cuántos reportes hay por estado | Terminado | PA1/PA2 conservada |
| HU26 | Consultar reportes de un rango de fechas | Terminado | PA1/PA2 conservada |
| HU27 | Exportar el listado de reportes | Terminado | PA1/PA2 conservada |
| HU28 | Consultar los reportes dados de baja | Terminado | PA1/PA2 conservada |
| HU29 | Restaurar un reporte dado de baja | Terminado | PA1/PA2 conservada |
| HU30 | Ver la distribución de reportes por ubicación | Terminado | PA1/PA2 conservada |
| HU31 | Consultar la actividad diaria de reportes | Terminado | PA1/PA2 conservada |
| HU32 | Identificar reportes pendientes desde hace más de un día | Terminado | PA1/PA2 conservada |
| HU33 | Crear cuentas | Terminado | PA1/PA2 conservada |
| HU34 | Asignar un rol a cada usuario | Pendiente | PA1/PA2 conservada |
| HU35 | Desactivar una cuenta | Terminado | PA1/PA2 conservada |
| HU36 | Consultar un registro de acciones | Terminado | PA1/PA2 conservada |
| HU37 | Adjuntar una fuente de recepción al reporte | Pendiente | PA1/PA2 conservada |
| HU38 | Marcar la ubicación como aproximada | Pendiente | PA1/PA2 conservada |
| HU39 | Registrar coordenadas verificadas | Terminado | PA1/PA2 conservada |
| HU40 | Descargar un resumen de reportes verificados | Pendiente | PA1/PA2 conservada |
| HU41 | Importar los catálogos iniciales desde CSV | Terminado | Incremento PA3 |
| HU42 | Clasificar el sismo con un tipo de alerta activo | Terminado | Incremento PA3 |
| HU43 | Registrar un reporte de daño asociado a un sismo | Terminado | Incremento PA3 |
| HU44 | Consultar los daños asociados a un sismo | Terminado | Incremento PA3 |
| HU45 | Autenticar y autorizar las operaciones del MVP | Terminado | Incremento PA4 |
| HU46 | Consultar un dashboard operativo filtrable | Terminado | Incremento PA4 |
| HU47 | Importar íntegramente el archivo distrital del curso | Terminado | Incremento PA4 |
| HU48 | Navegar listados paginados y ordenados | Terminado | Incremento PA4 |
| HU49 | Administrar estaciones de monitoreo | Terminado | EI |
| HU50 | Vincular una estación a un sismo | Terminado | EI |
| HU51 | Actualizar el seguimiento de un sismo | Terminado | EI |
| HU52 | Consultar el historial de seguimiento | Terminado | EI |
| HU53 | Visualizar sismos en el mapa | Terminado | EI |
| HU54 | Consultar el catálogo sísmico externo | Terminado | EI |
| HU55 | Procesar una carga en segundo plano | Terminado | EI |
| HU56 | Consultar el estado de mi importación | Terminado | EI |
| HU57 | Consultar reportes gráficos filtrables | Terminado | EI |
| HU58 | Exportar los reportes gráficos | Terminado | EI |
| HU59 | Ver el avance de una importación | Terminado | EI |
| HU60 | Organizar la bandeja de seguimiento | Terminado | EI |
| HU61 | Importar estaciones desde CSV | Terminado | EI |
| HU62 | Ver las estaciones en el mapa | Terminado | EI |

Los criterios de etapas previas se conservan en `backlog-ei.json`. Los casos ejecutados y las capturas se encuentran en `../evidencias/`.
