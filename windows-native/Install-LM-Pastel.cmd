@echo off
setlocal
set "DEST=%LOCALAPPDATA%\Programs\LM Pastel"
if not exist "%~dp0LM-Pastel.exe" (
  echo Extract the entire ZIP first, then run this installer.
  pause
  exit /b 1
)
mkdir "%DEST%" 2>nul
robocopy "%~dp0." "%DEST%" /E /XD obj bin >nul
if errorlevel 8 (
  echo Copy failed. Close LM Pastel and retry.
  pause
  exit /b 1
)
powershell -NoProfile -Command "$w=New-Object -ComObject WScript.Shell; $p=Join-Path ([Environment]::GetFolderPath('Programs')) 'LM Pastel.lnk'; $s=$w.CreateShortcut($p); $s.TargetPath=Join-Path $env:DEST 'LM-Pastel.exe'; $s.WorkingDirectory=$env:DEST; $s.Save()"
if errorlevel 1 (
  echo App copied but shortcut creation failed. Open "%DEST%\LM-Pastel.exe".
  pause
  exit /b 1
)
echo LM Pastel installed. Open LM Pastel from the Start menu.
pause
