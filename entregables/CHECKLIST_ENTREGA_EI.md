# Checklist de entrega · Evaluación Integral

Grupo 8 · NRC 3703 · Desarrollo de Aplicaciones Empresariales Avanzado · 2026-02.

## Archivos

| Archivo | Contenido |
| --- | --- |
| `EI_Registro_Interno_de_Sismos_NRC_3703.pdf` | Informe de 45 páginas: carátula, integrantes, objetivo, desarrollo (MVP, arquitectura, reportes, historias, casos de uso, seguridad, hilos, API, calidad, guion), criterios, conclusiones, referencias APA y anexos. |
| `EI_Proyecto_Sismos_NRC_3703.zip` | Código, `bin/sismos-ei.jar`, esquema SQL, CSV del curso y de demostración, documentación, scripts de prueba y evidencias. Sin `.env` ni claves personales. |
| `SHA256SUMS_EI.txt` | Huellas SHA-256 del PDF y del ZIP. |
| `GUIA_EXPOSICION_EI.md` | Cuadro de exposición, preparación y parlamentos por integrante. |
| `guiones-ei/` | Cuadro y coordinación de la grabación por partes y un guion PDF por integrante. |

## Comprobado

- [x] `mvn verify`: 73 pruebas, 0 fallas.
- [x] 14 casos en navegador real contra MySQL (`evidencias/pruebas-web-ei.json`: APROBADO).
- [x] 11 reportes gráficos dibujados, con filtros, tabla, PNG, CSV e impresión.
- [x] Importación en hilo dedicado con barra de progreso (2.400 filas).
- [x] API USGS con caché y respaldo.
- [x] 62 historias, 45 terminadas; CU01–CU12 operativos.
- [x] ZIP sin `.env`; el JAR contiene las plantillas vigentes.

## Pendiente del grupo

- [ ] Confirmar nombres, correos, porcentajes y el periodo (la guía EI dice 2026-02; la PA4 usó 2026-20).
- [ ] Enviar a cada integrante su guion de `guiones-ei/` (y el informe o el ZIP según el cuadro de coordinación).
- [ ] Cada uno ensaya con cronómetro y graba su parte por separado (Sebastián → Adriano → Fabrizio → Luis); total 14:15, máximo 15:00.
- [ ] Unir los cuatro videos en orden y revisar la duración final.
- [ ] Revisar audio, legibilidad y duración; subir PDF, ZIP y video.

Los datos de `datos/demo/` son sintéticos. Las cuentas `admin`, `operador` y `lector` son solo para el entorno local.
