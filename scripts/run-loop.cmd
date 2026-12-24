@echo off
rem Runs ContextSwitcher until it is really quit: exit code 55 means "Restart to
rem update" was clicked, so pull, rebuild and start it again. Any other code ends
rem the loop.
cd /d "%~dp0.."
rem Tells the app a restart request will be acted on (AppUpdate.RUN_LOOP_ENV).
set CONTEXTSWITCHER_RUN_LOOP=1
:loop
call git pull --no-rebase || exit /b 1
rem --no-watch-fs: watching starts by listing every drive and hangs on an unreachable
rem network drive. --no-daemon: the next build is a restart away, so an idle daemon
rem would only hold memory.
call gradlew.bat --no-daemon --no-watch-fs :app:jpackageImage || exit /b 1
call jbang changelog-news@koppor/changelog-news --icon extension/chrome/icon-128.png || exit /b 1
app\build\jpackage\image\ContextSwitcher\ContextSwitcher.exe
if %errorlevel% equ 55 goto loop
exit /b %errorlevel%
