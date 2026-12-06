@echo off
rem Abre el puerto 8765 en el cortafuegos de Windows para que el móvil llegue a Cerebro por la Wi-Fi.
rem Solo en redes privadas (la de casa). Si tu Wi-Fi está marcada como "pública", ofrece cambiarla.
chcp 65001 >nul
net session >nul 2>&1
if errorlevel 1 (
  rem Sin permisos de administrador: se vuelve a lanzar pidiéndolos (aviso de Windows "¿Permitir cambios?")
  powershell -NoProfile -Command "Start-Process -FilePath '%~f0' -Verb RunAs" >nul 2>&1
  exit /b
)
netsh advfirewall firewall delete rule name="Cerebro local" >nul 2>&1
netsh advfirewall firewall add rule name="Cerebro local" dir=in action=allow protocol=TCP localport=8765 profile=private,domain >nul
echo Puerto 8765 abierto para redes privadas.
if not exist "%~dp0datos\estado" mkdir "%~dp0datos\estado"
echo ok> "%~dp0datos\estado\movil-permitido"
echo.
for /f "usebackq delims=" %%n in (`powershell -NoProfile -Command "(Get-NetConnectionProfile | Where-Object NetworkCategory -eq 'Public' | Select-Object -ExpandProperty Name) -join ', '"`) do set "PUBLICAS=%%n"
if defined PUBLICAS (
  echo Tu red "%PUBLICAS%" está marcada como PÚBLICA y Windows bloquea ahí las conexiones del móvil.
  choice /C SN /M "¿Es la Wi-Fi de tu casa y quieres marcarla como privada"
  if not errorlevel 2 (
    powershell -NoProfile -Command "Get-NetConnectionProfile | Where-Object NetworkCategory -eq 'Public' | Set-NetConnectionProfile -NetworkCategory Private"
    echo Red marcada como privada.
  )
)
echo.
echo Direcciones de este PC para el móvil:
powershell -NoProfile -Command "Get-NetIPAddress -AddressFamily IPv4 | Where-Object { $_.IPAddress -notmatch '^(127|169\.254)\.' } | ForEach-Object { '  http://' + $_.IPAddress + ':8765' }"
echo.
pause
