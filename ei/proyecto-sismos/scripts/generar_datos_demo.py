"""Genera los CSV sintéticos de demostración de la EI con semilla fija (reproducible).

    python scripts/generar_datos_demo.py

Produce en datos/demo/:
  - estaciones_demo.csv            15 estaciones de monitoreo (códigos EST-DEMO-*)
  - historico_sismos_2025_2026.csv  histórico de reportes 2025-2026 (códigos SIS-HIS-2025/2026-*), se carga antes de la demostración
  - historico_sismos_2023_2024.csv  histórico 2023-2024 (2.400 filas) para mostrar en vivo la importación con hilo y barra de avance
  - danos_demo.csv                  reportes de daño de los eventos de mayor magnitud

Los datos NO son registros reales ni estadísticas oficiales: imitan la geografía sísmica del Perú
(subducción costera, sismos intermedios en la sierra y profundos en Ucayali y Madre de Dios) para
que el panel, los reportes gráficos y el mapa puedan demostrarse con volumen suficiente.
"""
from pathlib import Path
from datetime import datetime, timedelta
import csv
import math
import random

RAIZ = Path(__file__).resolve().parents[1]
DEMO = RAIZ / 'datos' / 'demo'
SEMILLA = 3703
INICIO = datetime(2025, 1, 1, 0, 0)
FIN = datetime(2026, 12, 16, 23, 0)
TOTAL = 720

# ubigeo, ciudad, latitud, longitud, peso, perfil de profundidad, desplazamiento al mar (grados)
ZONAS = [
    ('150101', 'Lima', -12.046, -77.043, 12, 'costa', 0.6),
    ('070101', 'Callao', -12.056, -77.118, 4, 'costa', 0.7),
    ('150501', 'Cañete', -13.077, -76.387, 5, 'costa', 0.6),
    ('150801', 'Huacho', -11.107, -77.605, 4, 'costa', 0.5),
    ('110101', 'Ica', -14.068, -75.729, 7, 'costa', 0.8),
    ('110501', 'Pisco', -13.710, -76.203, 5, 'costa', 0.6),
    ('110201', 'Chincha Alta', -13.418, -76.132, 3, 'costa', 0.6),
    ('040101', 'Arequipa', -16.399, -71.537, 9, 'sur', 0.0),
    ('040401', 'Aplao', -16.077, -72.492, 3, 'sur', 0.0),
    ('040501', 'Chivay', -15.638, -71.601, 3, 'volcan', 0.0),
    ('180101', 'Moquegua', -17.194, -70.935, 4, 'sur', 0.0),
    ('180301', 'Ilo', -17.646, -71.337, 4, 'costa', 0.4),
    ('230101', 'Tacna', -18.014, -70.253, 6, 'sur', 0.0),
    ('020101', 'Huaraz', -9.530, -77.528, 3, 'sierra', 0.0),
    ('021801', 'Chimbote', -9.075, -78.594, 4, 'costa', 0.6),
    ('130101', 'Trujillo', -8.112, -79.029, 4, 'costa', 0.6),
    ('140101', 'Chiclayo', -6.771, -79.841, 3, 'costa', 0.6),
    ('200101', 'Piura', -5.194, -80.632, 4, 'costa', 0.7),
    ('200601', 'Sullana', -4.904, -80.685, 2, 'costa', 0.8),
    ('240101', 'Tumbes', -3.567, -80.451, 3, 'costa', 0.5),
    ('050101', 'Ayacucho', -13.160, -74.226, 5, 'intermedio', 0.0),
    ('080101', 'Cusco', -13.532, -71.968, 4, 'sierra', 0.0),
    ('210101', 'Puno', -15.840, -70.022, 3, 'intermedio_profundo', 0.0),
    ('120101', 'Huancayo', -12.065, -75.205, 3, 'sierra', 0.0),
    ('090101', 'Huancavelica', -12.787, -74.973, 2, 'intermedio', 0.0),
    ('030101', 'Abancay', -13.637, -72.879, 2, 'intermedio', 0.0),
    ('060101', 'Cajamarca', -7.164, -78.510, 2, 'sierra', 0.0),
    ('010101', 'Chachapoyas', -6.230, -77.872, 2, 'sierra', 0.0),
    ('220101', 'Moyobamba', -6.034, -76.972, 3, 'sierra', 0.0),
    ('100101', 'Huánuco', -9.930, -76.242, 2, 'intermedio', 0.0),
    ('190101', 'Cerro de Pasco', -10.683, -76.256, 1, 'intermedio', 0.0),
    ('160101', 'Iquitos', -3.749, -73.254, 3, 'loreto', 0.0),
    ('250101', 'Pucallpa', -8.379, -74.554, 4, 'profundo', 0.0),
    ('170101', 'Puerto Maldonado', -12.593, -69.189, 2, 'profundo', 0.0),
]

ESTACIONES = [
    ('EST-DEMO-LIM', 'Estación Lima Centro', '150101', -12.0464, -77.0428),
    ('EST-DEMO-CAN', 'Estación Cañete', '150501', -13.0770, -76.3870),
    ('EST-DEMO-ICA', 'Estación Ica', '110101', -14.0678, -75.7286),
    ('EST-DEMO-ARE', 'Estación Arequipa', '040101', -16.3988, -71.5369),
    ('EST-DEMO-MOQ', 'Estación Moquegua', '180101', -17.1940, -70.9350),
    ('EST-DEMO-TAC', 'Estación Tacna', '230101', -18.0140, -70.2530),
    ('EST-DEMO-CHI', 'Estación Chimbote', '021801', -9.0750, -78.5940),
    ('EST-DEMO-TRU', 'Estación Trujillo', '130101', -8.1120, -79.0290),
    ('EST-DEMO-PIU', 'Estación Piura', '200101', -5.1940, -80.6320),
    ('EST-DEMO-AYA', 'Estación Ayacucho', '050101', -13.1600, -74.2260),
    ('EST-DEMO-CUS', 'Estación Cusco', '080101', -13.5320, -71.9680),
    ('EST-DEMO-PUN', 'Estación Puno', '210101', -15.8400, -70.0220),
    ('EST-DEMO-HYO', 'Estación Huancayo', '120101', -12.0650, -75.2050),
    ('EST-DEMO-PUC', 'Estación Pucallpa', '250101', -8.3790, -74.5540),
    ('EST-DEMO-IQT', 'Estación Iquitos', '160101', -3.7490, -73.2540),
]

PERFIL = {  # (mínimo, máximo) en km
    'costa': [(8, 45, .55), (45, 75, .35), (75, 130, .10)],
    'sur': [(20, 70, .45), (70, 140, .45), (140, 200, .10)],
    'volcan': [(3, 20, .8), (20, 40, .2)],
    'sierra': [(5, 35, .65), (35, 90, .35)],
    'intermedio': [(70, 140, .8), (40, 70, .2)],
    'intermedio_profundo': [(150, 260, .85), (90, 150, .15)],
    'loreto': [(90, 140, .85), (20, 60, .15)],
    'profundo': [(560, 640, .85), (120, 200, .15)],
}
DIRECCIONES = ['N', 'NE', 'E', 'SE', 'S', 'SO', 'O', 'NO']


def distancia_km(lat1, lon1, lat2, lon2):
    r = 6371.0
    p1, p2 = math.radians(lat1), math.radians(lat2)
    dp, dl = p2 - p1, math.radians(lon2 - lon1)
    a = math.sin(dp / 2) ** 2 + math.cos(p1) * math.cos(p2) * math.sin(dl / 2) ** 2
    return 2 * r * math.asin(math.sqrt(a))


def rumbo(lat0, lon0, lat, lon):
    ang = (math.degrees(math.atan2(lon - lon0, lat - lat0)) + 360) % 360
    return DIRECCIONES[int((ang + 22.5) // 45) % 8]


def profundidad(rnd, perfil):
    x = rnd.random()
    acumulado = 0
    for minimo, maximo, peso in PERFIL[perfil]:
        acumulado += peso
        if x <= acumulado:
            return round(rnd.uniform(minimo, maximo), 1)
    minimo, maximo, _ = PERFIL[perfil][-1]
    return round(rnd.uniform(minimo, maximo), 1)


def alerta(m, rnd):
    if m >= 6.0:
        return 'EMER'
    if m >= 5.0:
        return 'ALER' if rnd.random() < .85 else 'EMER'
    if m >= 4.0:
        return 'PREV' if rnd.random() < .9 else 'ALER'
    return 'INFO' if rnd.random() < .9 else 'PREV'


def estado(fecha, rnd):
    dias = (FIN - fecha).days  # antigüedad respecto del corte de los datos
    x = rnd.random()
    if dias <= 3:
        return 'PENDIENTE' if x < .7 else 'EN_VERIFICACION'
    if dias <= 20:
        return 'PENDIENTE' if x < .3 else ('EN_VERIFICACION' if x < .6 else ('VERIFICADO' if x < .92 else 'DESCARTADO'))
    return 'VERIFICADO' if x < .74 else ('DESCARTADO' if x < .84 else ('EN_VERIFICACION' if x < .92 else 'PENDIENTE'))


def main():
    rnd = random.Random(SEMILLA)
    DEMO.mkdir(parents=True, exist_ok=True)

    with open(DEMO / 'estaciones_demo.csv', 'w', newline='', encoding='utf-8') as f:
        w = csv.writer(f, lineterminator='\n')
        w.writerow(['codigo', 'nombre', 'ubigeo', 'latitud', 'longitud', 'estado'])
        for codigo, nombre, ubigeo, lat, lon in ESTACIONES:
            w.writerow([codigo, nombre, ubigeo, f'{lat:.6f}', f'{lon:.6f}', 'ACTIVO'])

    eventos = historico(rnd, INICIO, FIN, TOTAL)
    escribir_historico('historico_sismos_2025_2026.csv', eventos)
    danos = []
    tipos = [('DAN-02', 'viviendas con daños', 'vivienda'), ('DAN-07', 'personas afectadas', 'población'),
             ('DAN-04', 'tramos de vía afectados', 'infraestructura'), ('DAN-05', 'servicios interrumpidos', 'servicios'),
             ('DAN-03', 'instituciones educativas afectadas', 'educación'), ('DAN-01', 'personas lesionadas', 'salud'),
             ('DAN-06', 'hectáreas de cultivo afectadas', 'agropecuario')]
    for e in eventos:
        m = float(e['magnitud'])
        superficial = float(e['profundidad_km']) < 70
        if e['estado'] == 'DESCARTADO' or m < 4.8 or (not superficial and m < 5.6):
            continue
        cantidad_tipos = 1 if m < 5.3 else (2 if m < 6 else 3)
        for codigo, texto, _ in rnd.sample(tipos[:5] if m < 6 else tipos, cantidad_tipos):
            base = {'DAN-07': 40, 'DAN-02': 12, 'DAN-06': 15}.get(codigo, 3)
            cantidad = max(1, int(base * (m - 4.5) * rnd.uniform(0.6, 1.6)))
            danos.append([e['codigo'], codigo, cantidad,
                          f'Afectación reportada: {texto}, cantidad {cantidad}. Dato sintético de demostración.'])
    with open(DEMO / 'danos_demo.csv', 'w', newline='', encoding='utf-8') as f:
        w = csv.writer(f, lineterminator='\n')
        w.writerow(['sismo', 'tipo_dano', 'cantidad_afectada', 'descripcion'])
        w.writerows(danos)

    previo = historico(random.Random(SEMILLA + 1), datetime(2023, 1, 1), datetime(2024, 12, 31, 23, 0), 2400)
    escribir_historico('historico_sismos_2023_2024.csv', previo)
    print(f'{len(ESTACIONES)} estaciones, {len(eventos)} + {len(previo)} sismos, {len(danos)} reportes de daño')


def historico(rnd, inicio, fin, total):
    pesos = [z[4] for z in ZONAS]
    segundos = int((fin - inicio).total_seconds())
    fechas = sorted(inicio + timedelta(seconds=rnd.randrange(segundos)) for _ in range(total))
    eventos = []
    for n, fecha in enumerate(fechas, start=1):
        ubigeo, ciudad, lat0, lon0, _, perfil, mar = rnd.choices(ZONAS, weights=pesos)[0]
        lat = round(lat0 + rnd.uniform(-0.45, 0.45), 6)
        lon = round(lon0 - mar * rnd.uniform(0.3, 1.0) + rnd.uniform(-0.35, 0.35), 6)
        magnitud = round(min(7.6, 2.7 + rnd.expovariate(1.55)), 1)
        prof = profundidad(rnd, perfil)
        km = round(distancia_km(lat0, lon0, lat, lon))
        referencia = (f'{km} km al {rumbo(lat0, lon0, lat, lon)} de {ciudad}' if km >= 5 else f'Inmediaciones de {ciudad}')
        estacion = min(ESTACIONES, key=lambda e: distancia_km(e[3], e[4], lat, lon))
        lejana = distancia_km(estacion[3], estacion[4], lat, lon) > 220
        codigo_estacion = '' if lejana or rnd.random() < .12 else estacion[0]
        canal = rnd.choices(['LLAMADA', 'CORREO', 'MENSAJE'], weights=[45, 35, 20])[0]
        sin_coordenadas = rnd.random() < .04
        eventos.append({
            'codigo': f'SIS-HIS-{fecha.year}-{n:04d}',
            'fecha_hora': fecha.strftime('%Y-%m-%d %H:%M'),
            'magnitud': f'{magnitud:.1f}',
            'profundidad_km': f'{prof:.1f}',
            'referencia': referencia,
            'ubigeo': ubigeo,
            'tipo_alerta': alerta(magnitud, rnd),
            'canal': canal,
            'estado': estado(fecha, rnd),
            'latitud': '' if sin_coordenadas else f'{lat:.6f}',
            'longitud': '' if sin_coordenadas else f'{lon:.6f}',
            'observaciones': 'Registro histórico sintético para demostración académica; no es un dato oficial.',
            'estacion': codigo_estacion,
        })

    return eventos


def escribir_historico(nombre, eventos):
    with open(DEMO / nombre, 'w', newline='', encoding='utf-8') as f:
        w = csv.DictWriter(f, fieldnames=list(eventos[0].keys()), lineterminator='\n')
        w.writeheader()
        w.writerows(eventos)


if __name__ == '__main__':
    main()
