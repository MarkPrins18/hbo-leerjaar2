@echo off
rem Forwards port 8080 on the Android device(s) to this PC, so the app reaches http://localhost:8080.
rem Usage: scripts\android-device.bat [serial]   (run again after every reconnect)
setlocal enabledelayedexpansion

set "ADB="
where adb >nul 2>&1 && set "ADB=adb"
if not defined ADB if defined ANDROID_HOME if exist "%ANDROID_HOME%\platform-tools\adb.exe" set "ADB=%ANDROID_HOME%\platform-tools\adb.exe"
if not defined ADB if defined ANDROID_SDK_ROOT if exist "%ANDROID_SDK_ROOT%\platform-tools\adb.exe" set "ADB=%ANDROID_SDK_ROOT%\platform-tools\adb.exe"
if not defined ADB if exist "%LOCALAPPDATA%\Android\Sdk\platform-tools\adb.exe" set "ADB=%LOCALAPPDATA%\Android\Sdk\platform-tools\adb.exe"
if not defined ADB (
    echo adb niet gevonden. Installeer de Android SDK platform-tools of zet ANDROID_HOME.
    exit /b 1
)

"%ADB%" devices -l

set /a COUNT=0
for /f "skip=1 tokens=1,2" %%a in ('"%ADB%" devices') do (
    if "%%b"=="unauthorized" (
        echo %%a: geen toestemming. Zet USB-foutopsporing aan en bevestig "USB-foutopsporing toestaan" op het toestel.
    ) else if "%%b"=="offline" (
        echo %%a: offline. Koppel het toestel los en weer aan.
    ) else if "%%b"=="device" (
        if "%~1"=="" (set "MATCH=1") else if "%~1"=="%%a" (set "MATCH=1") else (set "MATCH=")
        if defined MATCH (
            "%ADB%" -s %%a reverse tcp:8080 tcp:8080 >nul && (
                echo %%a: localhost:8080 wijst nu naar deze pc.
                set /a COUNT+=1
            )
        )
    )
)

if %COUNT%==0 (
    if "%~1"=="" (echo Geen bruikbaar toestel gevonden. Sluit de tablet aan via USB of start een emulator.) else (echo Toestel %~1 niet gevonden of niet bruikbaar.)
    exit /b 1
)
exit /b 0
