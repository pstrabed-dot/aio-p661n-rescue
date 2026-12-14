@echo off
chcp 65001 >nul
cd /d "%~dp0"
title AIO BROM PC - P661N

where py >nul 2>nul
if %errorlevel%==0 (
  set "PY=py"
) else (
  where python >nul 2>nul
  if %errorlevel%==0 (
    set "PY=python"
  ) else (
    echo Python belum terpasang di PC ini.
    echo Pasang Python dari https://www.python.org/downloads/
    echo Saat pasang, centang "Add python.exe to PATH".
    echo Sesudah itu klik MULAI.bat ini lagi.
    pause
    exit /b 1
  )
)

%PY% -c "import serial" >nul 2>nul
if not %errorlevel%==0 (
  echo Memasang pyserial sekali saja, butuh internet...
  %PY% -m pip install --user pyserial
  if not %errorlevel%==0 (
    echo Gagal memasang pyserial. Cek internet PC, lalu coba lagi.
    pause
    exit /b 1
  )
)

start "" %PY%w aio_brom_pc.pyw 2>nul || %PY% aio_brom_pc.pyw
