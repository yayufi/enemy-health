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
echo Enemy Health Frame 1.0.2 - development client
echo Everyone starts with the Thin style, 180 wide, also after using an older version.
echo Untick Thin style for the high bar. Your other settings stay.
echo With 2 or 3 enemies on screen, the current one has a red name in Thin or a red frame in the high one.
echo The overlay steps aside for bosses that have their own health bar in the game.
echo The overlay starts above the chat, on the right. If you moved it, the name stays where you put it.
echo Hold Alt and drag to move the overlay. Hold Alt and right-click to put it back above the chat.
echo Run Test-Enemy-Health.cmd to check the plugin without logging in.
echo A JDK 17 or 21 is required. The first run downloads Gradle and RuneLite.
call "%~dp0gradlew.bat" --no-daemon --console=plain -PruneLiteVersion=1.13.10 run
if errorlevel 1 (
  echo.
  echo Launch failed. See the messages above.
  pause
  exit /b 1
)
