@echo off
title Servidor Backend - Aforo ESP32-CAM
cd /d "%~dp0servidor"

:: ========================================================
:: CONFIGURACION DE LA IP DE LA CAMARA ESP32-CAM
:: Puedes cambiar la IP por defecto aqui si cambia tu red:
:: ========================================================
set "DEFAULT_IP=192.168.1.22"
:: ========================================================

cls
echo ========================================================
echo    SERVIDOR BACKEND - ESP32-CAM CONTROL DE AFORO
echo ========================================================
echo IP configurada por defecto: [%DEFAULT_IP%]
echo.
set "CAM_IP="
set /p "CAM_IP=Presiona ENTER para usar [%DEFAULT_IP%] o escribe una nueva IP: "
if "%CAM_IP%"=="" set "CAM_IP=%DEFAULT_IP%"

echo.
echo ========================================================
echo Conectando con ESP32-CAM en: %CAM_IP%
echo ========================================================
echo.
echo Verificando librerias necesarias...
python -m pip install fastapi uvicorn "uvicorn[standard]" websockets requests opencv-python numpy
echo.
echo Arrancando servidor en el puerto 8000...
echo (NO CIERRES ESTA VENTANA MIENTRAS USES LA APP ANDROID)
echo.
python server.py %CAM_IP%
pause
