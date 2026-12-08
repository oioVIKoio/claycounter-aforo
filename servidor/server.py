import sys
import os
import asyncio
import threading
import time
import cv2
import numpy as np
import requests
from fastapi import FastAPI, WebSocket, WebSocketDisconnect
from fastapi.responses import StreamingResponse

# ==============================================================================
# CONFIGURACIÓN DE TU ESP32-CAM Y DIRECCIÓN DE PASO
# ==============================================================================
DEFAULT_ESP32_IP = "192.168.1.22"

# Dirección de paso lateral:
# False = Caminar de Izquierda a Derecha es ENTRADA (+1)
# True  = Caminar de Derecha a Izquierda es ENTRADA (+1)
INVERTIR_DIRECCION = False

if len(sys.argv) > 1 and sys.argv[1].strip():
    raw_ip = sys.argv[1].strip()
elif os.getenv("ESP32_IP"):
    raw_ip = os.getenv("ESP32_IP").strip()
else:
    raw_ip = DEFAULT_ESP32_IP

ESP32_IP = raw_ip.replace("http://", "").replace("https://", "").strip().rstrip("/")

# El stream continuo va primero: /capture pide foto por foto y es mucho más lento
POSIBLES_URLS = [
    f"http://{ESP32_IP}:81/stream",    # Puerto 81: streaming continuo (CameraWebServer)
    f"http://{ESP32_IP}/stream",       # Streaming directo puerto 80
    f"http://{ESP32_IP}/capture",      # Respaldo: captura foto por foto
    f"http://{ESP32_IP}/cam-hi.jpg"
]

# Ancho al que se procesa y se envía el video (más grande = más lento)
ANCHO_PROCESO = 640
CALIDAD_JPEG = 80
# ==============================================================================

app = FastAPI(title="Backend Aforo ESP32-CAM con Detección IA")

aforo_actual = 0  # Comienza en 0 y solo sube o baja con personas reales
clientes_conectados = set()

latest_frame_bytes = None
latest_frame_id = 0
lock = threading.Lock()
url_activa = None

# Notificación visual temporal en el video al cruzar la línea
ultimo_evento_texto = ""
ultimo_evento_color = (0, 255, 0)
ultimo_evento_tiempo = 0

# Sesión persistente con Keep-Alive para no saturar los sockets de la ESP32
http_session = requests.Session()
adapter = requests.adapters.HTTPAdapter(pool_connections=1, pool_maxsize=2, max_retries=1)
http_session.mount("http://", adapter)


def probar_conexion_esp32():
    """Prueba cuál de los endpoints responde sin saturar la ESP32."""
    print(f"\n[DIAGNÓSTICO] Probando conexión con la ESP32-CAM en: {ESP32_IP}...")
    for url in POSIBLES_URLS:
        try:
            print(f" -> Probando: {url} ...", end=" ")
            resp = http_session.get(url, timeout=2.5, stream=True)
            ok = resp.status_code == 200
            # Cerrar la prueba: la ESP32 solo atiende un stream a la vez
            resp.close()
            if ok:
                print("¡ÉXITO!")
                return url
        except Exception as e:
            print(f"No disponible ({type(e).__name__})")
    return None


def leer_stream_mjpeg(stream_url):
    """Lectura continua del flujo MJPEG por una única conexión persistente."""
    try:
        resp = http_session.get(stream_url, stream=True, timeout=10)
        bytes_data = bytes()

        # Bloques pequeños: no se espera a juntar mucho dato antes de procesar un cuadro
        for chunk in resp.iter_content(chunk_size=2048):
            if not chunk:
                break
            bytes_data += chunk

            # Si llegaron varios cuadros juntos, quedarse solo con el más reciente
            # para que el video no acumule retraso
            jpg = None
            while True:
                inicio = bytes_data.find(b'\xff\xd8')
                fin = bytes_data.find(b'\xff\xd9', inicio + 2) if inicio != -1 else -1
                if inicio == -1 or fin == -1:
                    break
                jpg = bytes_data[inicio:fin + 2]
                bytes_data = bytes_data[fin + 2:]

            if jpg is not None:
                frame = cv2.imdecode(np.frombuffer(jpg, dtype=np.uint8), cv2.IMREAD_COLOR)
                if frame is not None:
                    yield frame
    except Exception as e:
        print(f"[STREAM] Error en flujo MJPEG: {e}")


def leer_captura_continua(capture_url):
    """Lectura de /capture reutilizando el MISMO socket TCP con tolerancia a fallos."""
    fallos_consecutivos = 0
    while True:
        try:
            resp = http_session.get(capture_url, timeout=3.5)
            if resp.status_code == 200 and resp.content:
                arr = np.asarray(bytearray(resp.content), dtype=np.uint8)
                frame = cv2.imdecode(arr, cv2.IMREAD_COLOR)
                if frame is not None:
                    fallos_consecutivos = 0
                    yield frame
            time.sleep(0.06)
        except Exception as e:
            fallos_consecutivos += 1
            if fallos_consecutivos >= 4:
                print(f"[CAPTURE] Interrupción tras 4 intentos ({e}). Reconectando...")
                break
            time.sleep(0.3)


# ==============================================================================
# SEGUIMIENTO Y CONTEO DE PERSONAS DE PASO LATERAL
# ==============================================================================
class CentroidTracker:
    def __init__(self, max_disappeared=12, max_distance=180):
        self.next_id = 1
        self.objects = {}       # id -> (cx, cy)
        self.disappeared = {}   # id -> int
        self.origin = {}        # id -> "LEFT" | "RIGHT" (lado de inicio del paso lateral)
        self.counted = {}       # id -> bool
        self.max_disappeared = max_disappeared
        self.max_distance = max_distance

    def register(self, centroid, linea_x):
        self.objects[self.next_id] = centroid
        self.disappeared[self.next_id] = 0
        # Guarda el lado por el que apareció la persona al caminar lateralmente
        self.origin[self.next_id] = "LEFT" if centroid[0] < linea_x else "RIGHT"
        self.counted[self.next_id] = False
        self.next_id += 1

    def deregister(self, object_id):
        self.objects.pop(object_id, None)
        self.disappeared.pop(object_id, None)
        self.origin.pop(object_id, None)
        self.counted.pop(object_id, None)

    def update(self, rects, linea_x):
        if len(rects) == 0:
            for object_id in list(self.disappeared.keys()):
                self.disappeared[object_id] += 1
                if self.disappeared[object_id] > self.max_disappeared:
                    self.deregister(object_id)
            return self.objects

        input_centroids = np.zeros((len(rects), 2), dtype="int")
        for i, (x, y, w, h) in enumerate(rects):
            input_centroids[i] = (int(x + w / 2), int(y + h / 2))

        if len(self.objects) == 0:
            for i in range(len(input_centroids)):
                self.register(input_centroids[i], linea_x)
        else:
            object_ids = list(self.objects.keys())
            object_centroids = list(self.objects.values())

            D = np.linalg.norm(np.array(object_centroids)[:, np.newaxis] - input_centroids, axis=2)
            rows = D.min(axis=1).argsort()
            cols = D.argmin(axis=1)[rows]

            used_rows = set()
            used_cols = set()

            for (row, col) in zip(rows, cols):
                if row in used_rows or col in used_cols:
                    continue
                if D[row, col] > self.max_distance:
                    continue

                object_id = object_ids[row]
                self.objects[object_id] = input_centroids[col]
                self.disappeared[object_id] = 0

                used_rows.add(row)
                used_cols.add(col)

            unused_rows = set(range(0, D.shape[0])).difference(used_rows)
            unused_cols = set(range(0, D.shape[1])).difference(used_cols)

            for row in unused_rows:
                object_id = object_ids[row]
                self.disappeared[object_id] += 1
                if self.disappeared[object_id] > self.max_disappeared:
                    self.deregister(object_id)

            for col in unused_cols:
                self.register(input_centroids[col], linea_x)

        return self.objects


def capturador_camara():
    """
    Hilo de procesamiento optimizado para PASO LATERAL:
    - Diseñado para personas caminando horizontalmente frente a la cámara (Izq <-> Der)
    - Detecta el lado de aparición y confirma el cruce de la línea central
    - Sensibilidad ajustada para tomas laterales
    """
    global latest_frame_bytes, latest_frame_id, aforo_actual, url_activa
    global ultimo_evento_texto, ultimo_evento_color, ultimo_evento_tiempo

    # Sustractor MOG2 con sensibilidad calibrada para interiores/laterales
    subtractor = cv2.createBackgroundSubtractorMOG2(history=300, varThreshold=25, detectShadows=True)
    tracker = CentroidTracker(max_disappeared=12, max_distance=180)

    # Elementos estructurantes para unir cuerpo completo al caminar
    kernel_close = cv2.getStructuringElement(cv2.MORPH_RECT, (7, 15))
    kernel_dilate = cv2.getStructuringElement(cv2.MORPH_RECT, (5, 5))

    while True:
        url_activa = probar_conexion_esp32()

        if not url_activa:
            print(f"[ALERTA] No se detectó stream en {ESP32_IP}. Reintentando en 4 segundos...")
            aviso = np.zeros((480, 640, 3), dtype=np.uint8)
            cv2.putText(aviso, "BUSCANDO ESP32-CAM...", (160, 200), cv2.FONT_HERSHEY_SIMPLEX, 0.8, (0, 255, 255), 2)
            cv2.putText(aviso, f"IP: {ESP32_IP}", (200, 240), cv2.FONT_HERSHEY_SIMPLEX, 0.6, (255, 255, 255), 1)
            cv2.putText(aviso, "Verifica que este en el mismo WiFi", (150, 280), cv2.FONT_HERSHEY_SIMPLEX, 0.5, (180, 180, 180), 1)
            _, buf = cv2.imencode('.jpg', aviso)
            with lock:
                latest_frame_bytes = buf.tobytes()
                latest_frame_id += 1
            time.sleep(4)
            continue

        print(f"[OK] Conectado exitosamente a la ESP32-CAM: {url_activa}")

        try:
            es_captura = ("capture" in url_activa or "cam-hi" in url_activa)
            generador = leer_captura_continua(url_activa) if es_captura else leer_stream_mjpeg(url_activa)

            for frame in generador:
                if frame is None:
                    continue

                # Estandarizar el ancho a ANCHO_PROCESO (reducir si la cámara manda más grande)
                if frame.shape[1] != ANCHO_PROCESO:
                    escala = ANCHO_PROCESO / frame.shape[1]
                    interp = cv2.INTER_AREA if escala < 1 else cv2.INTER_LINEAR
                    frame = cv2.resize(frame, (ANCHO_PROCESO, int(frame.shape[0] * escala)), interpolation=interp)

                alto, ancho = frame.shape[:2]
                linea_x = ancho // 2

                # 1. MEJORA VISUAL Y NITIDEZ
                suave = cv2.GaussianBlur(frame, (0, 0), 2.0)
                frame = cv2.addWeighted(frame, 1.25, suave, -0.25, 0)

                # 2. DETECCIÓN DE SILUETAS LATERALES
                gris = cv2.cvtColor(frame, cv2.COLOR_BGR2GRAY)
                borroso = cv2.GaussianBlur(gris, (7, 7), 0)
                mascara = subtractor.apply(borroso)

                # Umbralizado para aislar movimiento sólido
                _, thresh = cv2.threshold(mascara, 200, 255, cv2.THRESH_BINARY)
                # Unir cabeza, torso y piernas en una sola silueta
                cerrado = cv2.morphologyEx(thresh, cv2.MORPH_CLOSE, kernel_close)
                dilatado = cv2.dilate(cerrado, kernel_dilate, iterations=2)
                contornos, _ = cv2.findContours(dilatado, cv2.RETR_EXTERNAL, cv2.CHAIN_APPROX_SIMPLE)

                rects = []
                for c in contornos:
                    area = cv2.contourArea(c)
                    # Umbral lateral: 1200 px permite detectar personas caminando a distancia media
                    if area < 1200 or area > (alto * ancho * 0.80):
                        continue
                    x, y, w, h = cv2.boundingRect(c)
                    if h < 40:
                        continue
                    rects.append((x, y, w, h))

                # 3. RASTREO Y CRUCE LATERAL DE LA LÍNEA
                objetos = tracker.update(rects, linea_x)

                for obj_id, centroid in objetos.items():
                    cx, cy = centroid
                    origen = tracker.origin.get(obj_id, "NONE")
                    ya_contado = tracker.counted.get(obj_id, False)

                    # Dibujar punto centroide y estatus de seguimiento
                    color_tracker = (0, 255, 0) if not ya_contado else (180, 180, 180)
                    cv2.circle(frame, (cx, cy), 6, color_tracker, -1)
                    cv2.putText(frame, f"P#{obj_id} [{origen}]", (cx - 25, cy - 12),
                                cv2.FONT_HERSHEY_SIMPLEX, 0.45, color_tracker, 1)

                    if not ya_contado:
                        # CASO A: Apareció en la izquierda y cruzó al lado derecho
                        if origen == "LEFT" and cx >= (linea_x + 8):
                            tracker.counted[obj_id] = True
                            if not INVERTIR_DIRECCION:
                                aforo_actual += 1
                                ultimo_evento_texto = "ENTRADA DETECTADA (+1)"
                                ultimo_evento_color = (0, 255, 0)
                            else:
                                aforo_actual = max(0, aforo_actual - 1)
                                ultimo_evento_texto = "SALIDA DETECTADA (-1)"
                                ultimo_evento_color = (0, 0, 255)

                            ultimo_evento_tiempo = time.time()
                            print(f"[AFORO] {ultimo_evento_texto} (Persona #{obj_id}). Total: {aforo_actual}")

                        # CASO B: Apareció en la derecha y cruzó al lado izquierdo
                        elif origen == "RIGHT" and cx <= (linea_x - 8):
                            tracker.counted[obj_id] = True
                            if not INVERTIR_DIRECCION:
                                aforo_actual = max(0, aforo_actual - 1)
                                ultimo_evento_texto = "SALIDA DETECTADA (-1)"
                                ultimo_evento_color = (0, 0, 255)
                            else:
                                aforo_actual += 1
                                ultimo_evento_texto = "ENTRADA DETECTADA (+1)"
                                ultimo_evento_color = (0, 255, 0)

                            ultimo_evento_tiempo = time.time()
                            print(f"[AFORO] {ultimo_evento_texto} (Persona #{obj_id}). Total: {aforo_actual}")

                # Dibujar recuadros de personas activas
                for (x, y, w, h) in rects:
                    cv2.rectangle(frame, (x, y), (x + w, y + h), (0, 255, 255), 2)

                # 4. MARCADORES Y GUÍAS DE DIRECCIÓN EN PANTALLA
                # Línea divisoria central
                cv2.line(frame, (linea_x, 0), (linea_x, alto), (0, 255, 0), 2)

                # Indicadores de sentido de paso lateral
                texto_izq = "--> ENTRADA (+1)" if not INVERTIR_DIRECCION else "<-- SALIDA (-1)"
                texto_der = "SALIDA (-1) <--" if not INVERTIR_DIRECCION else "ENTRADA (+1) -->"
                color_izq = (0, 255, 0) if not INVERTIR_DIRECCION else (0, 0, 255)
                color_der = (0, 0, 255) if not INVERTIR_DIRECCION else (0, 255, 0)

                cv2.rectangle(frame, (linea_x - 180, 10), (linea_x - 10, 42), (0, 0, 0), -1)
                cv2.putText(frame, texto_izq, (linea_x - 175, 32), cv2.FONT_HERSHEY_SIMPLEX, 0.55, color_izq, 2)

                cv2.rectangle(frame, (linea_x + 10, 10), (linea_x + 180, 42), (0, 0, 0), -1)
                cv2.putText(frame, texto_der, (linea_x + 15, 32), cv2.FONT_HERSHEY_SIMPLEX, 0.55, color_der, 2)

                # Banner con el último evento de cruce detectado
                if time.time() - ultimo_evento_tiempo < 2.0:
                    cv2.rectangle(frame, (linea_x - 160, alto - 65), (linea_x + 160, alto - 15), (0, 0, 0), -1)
                    cv2.putText(frame, ultimo_evento_texto, (linea_x - 150, alto - 30),
                                cv2.FONT_HERSHEY_SIMPLEX, 0.7, ultimo_evento_color, 2)

                # Indicadores en esquinas: Aforo actual y cantidad de personas en cuadro
                cv2.rectangle(frame, (10, alto - 45), (175, alto - 10), (0, 0, 0), -1)
                cv2.putText(frame, f"AFORO: {aforo_actual}", (20, alto - 20),
                            cv2.FONT_HERSHEY_SIMPLEX, 0.7, (255, 255, 255), 2)

                cv2.rectangle(frame, (10, 10), (160, 36), (0, 0, 0), -1)
                cv2.putText(frame, f"En cuadro: {len(objetos)}", (16, 28),
                            cv2.FONT_HERSHEY_SIMPLEX, 0.5, (0, 255, 255), 1)

                # Codificación JPEG hacia Android (calidad equilibrada para que pese poco)
                _, buffer = cv2.imencode('.jpg', frame, [cv2.IMWRITE_JPEG_QUALITY, CALIDAD_JPEG])
                with lock:
                    latest_frame_bytes = buffer.tobytes()
                    latest_frame_id += 1

        except Exception as e:
            print(f"[RECONEXIÓN] Se interrumpió la señal ({e}). Reintentando...")
            time.sleep(2)


# Iniciar captura de video en segundo plano
threading.Thread(target=capturador_camara, daemon=True).start()


def generar_mjpeg():
    """Genera la transmisión Multipart para la app Android (solo cuadros nuevos)."""
    ultimo_id = -1
    while True:
        with lock:
            frame = latest_frame_bytes
            frame_id = latest_frame_id

        if frame is not None and frame_id != ultimo_id:
            ultimo_id = frame_id
            yield (b'--frame\r\nContent-Type: image/jpeg\r\nContent-Length: '
                   + str(len(frame)).encode() + b'\r\n\r\n' + frame + b'\r\n')
        else:
            time.sleep(0.01)


@app.get("/")
def estado_servidor():
    return {
        "estado": "en_linea",
        "aforo_actual": aforo_actual,
        "esp32_ip": ESP32_IP,
        "clientes_conectados": len(clientes_conectados)
    }


@app.get("/reset")
def reset_aforo():
    """Permite reiniciar el aforo a 0 en cualquier momento."""
    global aforo_actual
    aforo_actual = 0
    return {"mensaje": "Aforo reiniciado a 0", "aforo_actual": aforo_actual}


@app.get("/set/{nuevo_valor}")
def set_aforo(nuevo_valor: int):
    """Permite ajustar manualmente el aforo si se necesita calibrar."""
    global aforo_actual
    aforo_actual = max(0, nuevo_valor)
    return {"aforo_actual": aforo_actual}


@app.get("/video_stream")
@app.get("/video_stream/")
@app.get("/stream")
def video_stream():
    return StreamingResponse(generar_mjpeg(), media_type="multipart/x-mixed-replace; boundary=frame")


@app.websocket("/ws/aforo")
@app.websocket("/ws/aforo/")
@app.websocket("/aforo")
@app.websocket("/ws")
async def websocket_aforo(websocket: WebSocket):
    """
    WebSocket sincronizado en tiempo real:
    Ya NO genera números aleatorios; envía el conteo real detectado por visión artificial.
    """
    global aforo_actual
    await websocket.accept()
    clientes_conectados.add(websocket)
    print(f"[WS] Dispositivo conectado. Total en sala: {len(clientes_conectados)}")

    ultimo_enviado = None
    try:
        # Enviar estado actual al conectarse
        await websocket.send_json({"conteo": aforo_actual})
        ultimo_enviado = aforo_actual

        while True:
            await asyncio.sleep(0.08)  # Comprueba cambios reales 12 veces por segundo
            if aforo_actual != ultimo_enviado:
                ultimo_enviado = aforo_actual
                await websocket.send_json({"conteo": aforo_actual})

    except WebSocketDisconnect:
        clientes_conectados.remove(websocket)
        print(f"[WS] Dispositivo desconectado. Total restante: {len(clientes_conectados)}")


if __name__ == "__main__":
    import uvicorn
    uvicorn.run(app, host="0.0.0.0", port=8000)
