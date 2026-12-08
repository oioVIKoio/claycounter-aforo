# CLAYCOUNTER · Control de aforo con ESP32-CAM

Proyecto académico de ciclo (Tecsup). Cuenta entradas y salidas de personas sin identificarlas y muestra el aforo y el video en una app Android.

```
ESP32-CAM ──MJPEG──▶ Servidor Python (OpenCV) ──video + WebSocket──▶ App Android
```

## Contenido
| Carpeta | Qué es |
|---|---|
| `app/` | App Android (Kotlin, Jetpack Compose, Material 3, MVVM) |
| `servidor/` | FastAPI + OpenCV: sustracción de fondo, seguimiento por centroides y línea virtual |
| `Diabla3000/` | Firmware de la ESP32-CAM (AI-Thinker), basado en el ejemplo CameraWebServer de Espressif |
| `modelo_3d/` | Carcasa (STL y script generador) |

## Puesta en marcha
1. **Cámara:** en `Diabla3000/Diabla3000.ino` pon tu red Wi-Fi de 2.4 GHz y carga el sketch. El monitor serie (115200) muestra su IP.
2. **Servidor:**
   ```bash
   cd servidor
   pip install -r requirements.txt
   python server.py IP_DE_LA_CAMARA
   ```
   En Windows también sirve `iniciar_servidor.bat`.
3. **App:** abre el proyecto en Android Studio y ejecútalo. PIN de acceso: `1234`. En un celular, pon la IP de tu PC en **Mi Perfil > Servidor Asignado** (el emulador usa `10.0.2.2:8000`).

## Instalación de la cámara
Fija, mirando el paso de costado: de izquierda a derecha cuenta una entrada y al revés una salida (se invierte con `INVERTIR_DIRECCION`).

## Estados del aforo
Verde: menos del 80 % del límite. Amarillo: desde el 80 %. Rojo: límite alcanzado. Gris: sin señal.
