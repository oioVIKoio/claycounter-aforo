"""Carcasa CLAYCOUNTER para ESP32-CAM + base USB (ESP32-CAM-MB) con antena externa.

Medidas en mm. Las de la seccion MEDIDAS son aproximadas: mide tu placa, cambia
esos valores y vuelve a ejecutar para regenerar los .stl y las imagenes.
Requiere: pip install trimesh manifold3d numpy pillow

Ejes: X = largo de la placa, Y = ancho, Z = hacia donde mira la camara.
"""
import sys
from pathlib import Path

import numpy as np
import trimesh
from PIL import Image

SALIDA = Path(__file__).resolve().parent

# ---------------------------- MEDIDAS (ajustar) ----------------------------
PLACA_X = 40.5        # largo de la placa
PLACA_Y = 27.0        # ancho de la placa
ALTO_PILA = 25.0      # desde la cara inferior de la base USB hasta la punta del lente
LENTE_DESDE_BORDE = 10.5  # centro del lente medido desde el borde del lado de la microSD
ANTENA_AGUJERO = 6.8  # conector SMA (usa el grosor real de tu conector + 0.5)
USB_ANCHO = 14.0      # hueco para el conector del cable
USB_ALTO = 11.0

# ---------------------------- DISENO ----------------------------
PARED = 2.0
HOLGURA_X = 0.5
HOLGURA_Y = 1.0
BOLSILLO_ANTENA = 10.0  # espacio interior para el conector y el cable de la antena
SOPORTE = 3.0           # altura de los apoyos bajo la base USB
LENTE_AGUJERO = 14.0
MARCO_LENTE = 20.0
MARCO_ALTO = 2.0
TAPA_ALTO = 2.0
PESTANA_ALTO = 2.0      # encaje de la tapa dentro de la caja
PESTANA_GROSOR = 1.5
JUEGO_TAPA = 0.2
OREJA_ANCHO = 14.0
OREJA_ALTO = 3.0
TORNILLO = 4.5
CAJA_X = PARED * 2 + HOLGURA_X * 2 + BOLSILLO_ANTENA + PLACA_X
CAJA_Y = PARED * 2 + HOLGURA_Y * 2 + PLACA_Y
INTERIOR_Z = SOPORTE + ALTO_PILA + 1.0
CAJA_Z = PARED + INTERIOR_Z
PLACA_X0 = PARED + HOLGURA_X + BOLSILLO_ANTENA
CENTRO_Y = CAJA_Y / 2
Z_BASE_USB = PARED + SOPORTE
LENTE_X = PLACA_X0 + LENTE_DESDE_BORDE
Z_ANTENA = PARED + INTERIOR_Z / 2


def caja(x0, x1, y0, y1, z0, z1):
    m = trimesh.creation.box(extents=(x1 - x0, y1 - y0, z1 - z0))
    m.apply_translation(((x0 + x1) / 2, (y0 + y1) / 2, (z0 + z1) / 2))
    return m


def cilindro(radio, alto, centro, eje="z"):
    m = trimesh.creation.cylinder(radius=radio, height=alto, sections=64)
    if eje == "x":
        m.apply_transform(trimesh.transformations.rotation_matrix(np.pi / 2, (0, 1, 0)))
    elif eje == "y":
        m.apply_transform(trimesh.transformations.rotation_matrix(np.pi / 2, (1, 0, 0)))
    m.apply_translation(centro)
    return m


def union(*mallas):
    return trimesh.boolean.union(list(mallas), engine="manifold")


def resta(a, *b):
    return trimesh.boolean.difference([a, *b], engine="manifold")


def crear_base():
    exterior = caja(0, CAJA_X, 0, CAJA_Y, 0, CAJA_Z)
    interior = caja(PARED, CAJA_X - PARED, PARED, CAJA_Y - PARED, PARED, CAJA_Z + 1)

    # Orejas para atornillar al marco de la puerta, en los extremos del largo
    y0, y1 = CENTRO_Y - OREJA_ANCHO / 2, CENTRO_Y + OREJA_ANCHO / 2
    z_oreja = OREJA_ALTO / 2
    orejas = [
        caja(-6, 0.1, y0, y1, 0, OREJA_ALTO),
        cilindro(OREJA_ANCHO / 2, OREJA_ALTO, (-6, CENTRO_Y, z_oreja)),
        caja(CAJA_X - 0.1, CAJA_X + 6, y0, y1, 0, OREJA_ALTO),
        cilindro(OREJA_ANCHO / 2, OREJA_ALTO, (CAJA_X + 6, CENTRO_Y, z_oreja)),
    ]
    cuerpo = resta(union(exterior, *orejas), interior)

    # Apoyos en los extremos: los pines de la base USB quedan en los bordes largos
    apoyo_y0, apoyo_y1 = CENTRO_Y - 7.5, CENTRO_Y + 7.5
    apoyos = [
        caja(PLACA_X0, PLACA_X0 + 5, apoyo_y0, apoyo_y1, PARED - 0.1, Z_BASE_USB),
        caja(PLACA_X0 + PLACA_X - 5, PLACA_X0 + PLACA_X, apoyo_y0, apoyo_y1, PARED - 0.1, Z_BASE_USB),
        # Tope para que la placa no se deslice hacia el bolsillo de la antena
        caja(PLACA_X0 - 1.5, PLACA_X0 - 0.1, CENTRO_Y - 5, CENTRO_Y + 5, PARED - 0.1, Z_BASE_USB + 3),
    ]
    cuerpo = union(cuerpo, *apoyos)

    huecos = [
        cilindro(TORNILLO / 2, OREJA_ALTO + 2, (-6, CENTRO_Y, z_oreja)),
        cilindro(TORNILLO / 2, OREJA_ALTO + 2, (CAJA_X + 6, CENTRO_Y, z_oreja)),
        # Antena, en la pared del lado de la microSD
        cilindro(ANTENA_AGUJERO / 2, PARED + 2, (PARED / 2, CENTRO_Y, Z_ANTENA), "x"),
        # Cable USB, en la pared opuesta
        caja(CAJA_X - PARED - 1, CAJA_X + 1,
             CENTRO_Y - USB_ANCHO / 2, CENTRO_Y + USB_ANCHO / 2,
             OREJA_ALTO, OREJA_ALTO + USB_ALTO),
    ]
    # Ventilacion en las paredes largas
    for x in (PLACA_X0 + 16, PLACA_X0 + 24, PLACA_X0 + 32):
        huecos.append(caja(x - 1.5, x + 1.5, -1, CAJA_Y + 1, CAJA_Z - 12, CAJA_Z - 4))
    return resta(cuerpo, *huecos)


def crear_tapa():
    placa = caja(0, CAJA_X, 0, CAJA_Y, CAJA_Z, CAJA_Z + TAPA_ALTO)
    marco = caja(LENTE_X - MARCO_LENTE / 2, LENTE_X + MARCO_LENTE / 2,
                 CENTRO_Y - MARCO_LENTE / 2, CENTRO_Y + MARCO_LENTE / 2,
                 CAJA_Z + TAPA_ALTO - 0.1, CAJA_Z + TAPA_ALTO + MARCO_ALTO)

    x0, x1 = PARED + JUEGO_TAPA, CAJA_X - PARED - JUEGO_TAPA
    y0, y1 = PARED + JUEGO_TAPA, CAJA_Y - PARED - JUEGO_TAPA
    z0, z1 = CAJA_Z - PESTANA_ALTO, CAJA_Z + 0.1
    encaje = resta(
        caja(x0, x1, y0, y1, z0, z1),
        caja(x0 + PESTANA_GROSOR, x1 - PESTANA_GROSOR,
             y0 + PESTANA_GROSOR, y1 - PESTANA_GROSOR, z0 - 1, z1 + 1),
    )
    agujero = cilindro(LENTE_AGUJERO / 2, 20, (LENTE_X, CENTRO_Y, CAJA_Z + 2))
    return resta(union(placa, marco, encaje), agujero)


def crear_antena():
    """Solo de referencia: antena tipo goma de 60 mm con conector SMA."""
    rosca = cilindro(3.2, 18, (1, CENTRO_Y, Z_ANTENA), "x")  # de x=-8 a x=10, cruza la pared
    tuerca = cilindro(4.5, 3, (-1.5, CENTRO_Y, Z_ANTENA), "x")
    cuerpo = cilindro(4.0, 60, (-37, CENTRO_Y, Z_ANTENA), "x")
    return union(rosca, tuerca, cuerpo)


def crear_placas():
    """Volumen aproximado de la pila de placas, para comprobar que entra."""
    x0, x1 = PLACA_X0, PLACA_X0 + PLACA_X
    y0, y1 = CENTRO_Y - PLACA_Y / 2, CENTRO_Y + PLACA_Y / 2
    z = Z_BASE_USB
    lente_top = z + ALTO_PILA
    return {
        "base USB": caja(x0, x1, y0, y1, z, z + 10.6),
        "ESP32-CAM": caja(x0, x1, y0, y1, z + 10.6, z + 11.6 + 4.0),
        "camara": caja(LENTE_X - 6, LENTE_X + 6, CENTRO_Y - 6, CENTRO_Y + 6, z + 11.6 + 4.0, lente_top - 3.0),
        "lente": cilindro(4.0, 3.0, (LENTE_X, CENTRO_Y, lente_top - 1.5)),
        "conector USB": caja(x1 - 6, CAJA_X + 3, CENTRO_Y - 5.5, CENTRO_Y + 5.5, z + 1.6 - 1.0, z + 1.6 + 7.0),
    }


def renderizar(mallas, azimut, elevacion, ruta, tam=1000):
    """Vista ortografica con z-buffer. mallas = [(malla, color rgb 0-1), ...]"""
    az, el = np.radians(azimut), np.radians(elevacion)
    rz = np.array([[np.cos(az), -np.sin(az), 0], [np.sin(az), np.cos(az), 0], [0, 0, 1]])
    rx = np.array([[1, 0, 0], [0, np.cos(el), -np.sin(el)], [0, np.sin(el), np.cos(el)]])
    r = rx @ rz

    puntos = np.vstack([(r @ m.vertices.T).T for m, _ in mallas])
    minimo, maximo = puntos[:, :2].min(0), puntos[:, :2].max(0)
    s = tam * 2 * 0.86 / (maximo - minimo).max()
    centro = (minimo + maximo) / 2

    n = tam * 2
    zbuf = np.full((n, n), -np.inf)
    img = np.ones((n, n, 3))
    luz = np.array([0.35, 0.45, 0.82])
    luz = luz / np.linalg.norm(luz)

    for malla, color in mallas:
        v = (r @ malla.vertices.T).T
        px = (v[:, 0] - centro[0]) * s + n / 2
        py = n / 2 - (v[:, 1] - centro[1]) * s
        normales = (r @ malla.face_normals.T).T
        for f, nrm in zip(malla.faces, normales):
            if nrm[2] <= 0:
                continue
            xs, ys, zs = px[f], py[f], v[f, 2]
            x0, x1 = int(max(xs.min(), 0)), int(min(xs.max() + 1, n - 1))
            y0, y1 = int(max(ys.min(), 0)), int(min(ys.max() + 1, n - 1))
            if x1 < x0 or y1 < y0:
                continue
            d = (ys[1] - ys[2]) * (xs[0] - xs[2]) + (xs[2] - xs[1]) * (ys[0] - ys[2])
            if abs(d) < 1e-9:
                continue
            gx, gy = np.meshgrid(np.arange(x0, x1 + 1), np.arange(y0, y1 + 1))
            a = ((ys[1] - ys[2]) * (gx - xs[2]) + (xs[2] - xs[1]) * (gy - ys[2])) / d
            b = ((ys[2] - ys[0]) * (gx - xs[2]) + (xs[0] - xs[2]) * (gy - ys[2])) / d
            c = 1 - a - b
            dentro = (a >= 0) & (b >= 0) & (c >= 0)
            prof = a * zs[0] + b * zs[1] + c * zs[2]
            region = zbuf[y0:y1 + 1, x0:x1 + 1]
            visible = dentro & (prof > region)
            region[visible] = prof[visible]
            brillo = 0.5 + 0.5 * max(float(nrm @ luz), 0)
            img[y0:y1 + 1, x0:x1 + 1][visible] = np.array(color) * brillo

    # Contornos: oscurece los saltos de profundidad
    prof = np.where(np.isinf(zbuf), -1e4, zbuf)
    salto = np.zeros((n, n), bool)
    salto[:-1, :] |= np.abs(prof[1:, :] - prof[:-1, :]) > 1.0
    salto[:, :-1] |= np.abs(prof[:, 1:] - prof[:, :-1]) > 1.0
    img[salto] = img[salto] * 0.35

    Image.fromarray((img * 255).astype(np.uint8)).resize((tam, tam), Image.LANCZOS).save(ruta)


def main():
    base, tapa, antena = crear_base(), crear_tapa(), crear_antena()
    placas = crear_placas()

    base.export(SALIDA / "carcasa_base.stl")
    tapa.export(SALIDA / "carcasa_tapa.stl")
    # Un solo solido para Tinkercad: un solape minimo evita caras que solo se tocan
    tapa_unida = tapa.copy()
    tapa_unida.apply_translation((0, 0, -0.01))
    antena_unida = antena.copy()
    antena_unida.apply_translation((0.01, 0, 0))
    armada = union(base, tapa_unida)
    armada.export(SALIDA / "carcasa_armada.stl")
    union(armada, antena_unida).export(SALIDA / "carcasa_armada_con_antena.stl")

    # Comprobaciones
    print("Exterior caja X/Y/Z con tapa:", round(CAJA_X, 1), round(CAJA_Y, 1), round(CAJA_Z + TAPA_ALTO, 1))
    print("Tamano total con orejas y marco:", np.round(trimesh.util.concatenate([base, tapa]).extents, 1))
    print("Hermetica (malla cerrada): base", base.is_watertight, "| tapa", tapa.is_watertight)
    errores = 0
    for nombre, volumen in {**placas, "antena": antena}.items():
        for pieza, malla in (("base", base), ("tapa", tapa)):
            cruce = trimesh.boolean.intersection([volumen, malla], engine="manifold")
            v = cruce.volume if len(cruce.faces) else 0.0
            if v > 0.01:
                errores += 1
            print(f"  {nombre} vs {pieza}: {v:.2f} mm3 de choque")
    cruce = trimesh.boolean.intersection([base, tapa], engine="manifold")
    v = cruce.volume if len(cruce.faces) else 0.0
    print(f"  tapa vs base: {v:.2f} mm3 de choque")
    errores += v > 0.01
    print("Choques:", errores)

    azul, azul_claro, gris = (0.25, 0.47, 0.72), (0.43, 0.63, 0.84), (0.16, 0.17, 0.2)
    armada = [(base, azul), (tapa, azul_claro), (antena, gris)]
    renderizar(armada, 150, -60, SALIDA / "vista_1_frente.png")
    renderizar(armada, -60, -60, SALIDA / "vista_2_lateral_usb.png")
    renderizar(armada, 30, -120, SALIDA / "vista_3_atras.png")
    renderizar(armada, 0, 0, SALIDA / "vista_4_superior.png")

    # Vista interior, sin la tapa, para revisar como entran las placas
    colores = {"base USB": (0.1, 0.1, 0.12), "ESP32-CAM": (0.13, 0.35, 0.2), "camara": (0.75, 0.6, 0.2),
               "lente": (0.8, 0.15, 0.15), "conector USB": (0.6, 0.6, 0.62)}
    interior = [(base, azul)] + [(m, colores[k]) for k, m in placas.items()] + [(antena, gris)]
    renderizar(interior, 150, -50, SALIDA / "vista_interior.png")
    return errores


if __name__ == "__main__":
    sys.exit(1 if main() else 0)
