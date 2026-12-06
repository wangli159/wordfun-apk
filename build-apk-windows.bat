@echo off
setlocal
title WordFun - Build APK
cd /d "%~dp0"

echo ==================================================
echo   WordFun  -  one-click APK builder
echo ==================================================
echo.

rem ---------- 1) locate JDK bundled with Android Studio ----------
set "JH="
if exist "%ProgramFiles%\Android\Android Studio\jbr\bin\javac.exe" set "JH=%ProgramFiles%\Android\Android Studio\jbr"
if not defined JH if exist "%LOCALAPPDATA%\Programs\Android Studio\jbr\bin\javac.exe" set "JH=%LOCALAPPDATA%\Programs\Android Studio\jbr"
if not defined JH if exist "%ProgramFiles%\Android\Android Studio\jre\bin\javac.exe" set "JH=%ProgramFiles%\Android\Android Studio\jre"
if not defined JH if exist "%LOCALAPPDATA%\Android\Android Studio\jre\bin\javac.exe" set "JH=%LOCALAPPDATA%\Android\Android Studio\jre"

if not defined JH (
  echo [!] Android Studio JDK not found.
  echo     Please install Android Studio first: https://developer.android.com/studio
  echo     After installing, run this file again.
  echo.
  pause
  exit /b 1
)
set "JAVA_HOME=%JH%"
echo [1/3] JDK  : %JAVA_HOME%

rem ---------- 2) locate Android SDK ----------
if not defined ANDROID_HOME if exist "%LOCALAPPDATA%\Android\Sdk\platforms" set "ANDROID_HOME=%LOCALAPPDATA%\Android\Sdk"
if not defined ANDROID_SDK_ROOT if defined ANDROID_HOME set "ANDROID_SDK_ROOT=%ANDROID_HOME%"
if defined ANDROID_HOME (echo [2/3] SDK  : %ANDROID_HOME%) else (echo [2/3] SDK  : auto-detect by Gradle)

rem ---------- 3) build ----------
echo [3/3] Building now. First run downloads Gradle, may take 5-15 minutes.
echo       Keep the network on and do not close this window.
echo.
call gradlew.bat assembleDebug --no-daemon
if errorlevel 1 goto FAILED

set "APK=app\build\outputs\apk\debug\app-debug.apk"
if not exist "%APK%" goto FAILED

echo.
echo ==================================================
echo   [OK] APK is ready:
echo   %CD%\%APK%
echo.
copy /y "%APK%" "%USERPROFILE%\Desktop\WordFun.apk" >nul 2>&1
if exist "%USERPROFILE%\Desktop\WordFun.apk" echo   Also copied to Desktop as WordFun.apk
echo.
echo   Send that apk to your phone and tap it to install.
echo ==================================================
start "" "%CD%\app\build\outputs\apk\debug"
pause
exit /b 0

:FAILED
echo.
echo ==================================================
echo   [X] Build failed.
echo   1. Read the red lines above.
echo   2. If it says "Could not download gradle-8.7-bin.zip"
echo      open gradle\wrapper\gradle-wrapper.properties and
echo      switch distributionUrl to the mirror line already
echo      written there, then run this file again.
echo   3. If it says "Android SDK Platform 34 not found",
echo      open Android Studio once and install SDK 34.
echo   4. Otherwise send those red lines to the assistant.
echo ==================================================
pause
exit /b 1
