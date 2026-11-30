@echo off
rem Offscreen Swing interaction checks, Iteration 1 and 2 (Windows). Run build.bat first. Screens go to test-results\ui.
cd /d "%~dp0"
java -Djava.awt.headless=true -cp "build\classes;build\test-classes" com.eduludo.Model.Iteration1Check || exit /b 1
java -Djava.awt.headless=true -cp "build\classes;build\test-classes" com.eduludo.Model.Iteration2Check || exit /b 1
