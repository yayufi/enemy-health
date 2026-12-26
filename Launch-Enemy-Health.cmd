@echo off
setlocal
cd /d "%~dp0" || exit /b 1
if exist "%JAVA_HOME%\bin\javac.exe" goto java_ready
for %%V in (17 21) do (
  for /d %%D in ("%ProgramFiles%\Eclipse Adoptium\jdk-%%V*") do (
    if exist "%%~fD\bin\javac.exe" (
      set "JAVA_HOME=%%~fD"
      goto java_ready
    )
  )
)
set "JAVA_HOME="
where javac.exe >nul 2>nul
if errorlevel 1 (
  echo Install Temurin JDK 17 for Windows x64, then open this file again.
  echo https://adoptium.net/temurin/releases/?version=17
  pause
  exit /b 1
)
:java_ready
echo Enemy Health 1.0.0 - development client
echo Switching enemies moves the previous one to the left, or where Previous enemies says.
echo Set Fade timer to 60 in the plugin's settings to test switching slowly.
echo Bar width makes only the health bars longer. Scale makes everything bigger.
echo The bar steps aside for bosses that have their own health bar in the game.
echo Hold Alt and drag to move the bar. Hold Alt and right-click to put it back.
echo After you move it, the red name stays put when you change settings.
echo Run Test-Enemy-Health.cmd to check the plugin without logging in.
echo A JDK 17 or 21 is required. The first run downloads Gradle and RuneLite.
call "%~dp0gradlew.bat" --no-daemon --console=plain -PruneLiteVersion=1.13.10 run
if errorlevel 1 (
  echo.
  echo Launch failed. See the messages above.
  pause
  exit /b 1
)
