@echo off
rem ============================================================================
rem  EduLudo build (Windows). Needs only a JDK 17 or newer - no Maven, no internet.
rem  The test tools (JUnit 5, JaCoCo) and the SQLite driver are in the lib folder.
rem    build.bat          compile, run all JUnit 5 tests and the Swing checks with
rem                       coverage, create dist\EduLudo.jar
rem    build.bat exe      same, then create dist\EduLudo\EduLudo.exe (Java bundled)
rem ============================================================================
setlocal enabledelayedexpansion
cd /d "%~dp0"

where javac >nul 2>nul || (echo [ERROR] javac not found. Install a JDK 17+ and add it to PATH. & exit /b 1)
set JUNIT=lib\junit-platform-console-standalone-1.11.4.jar
set JACOCO_AGENT=lib\org.jacoco.agent-0.8.12-runtime.jar
set JACOCO_CLI=lib\org.jacoco.cli-0.8.12-nodeps.jar
set SQLITE=lib\sqlite-jdbc-3.55.0.0.jar
for %%f in (%JUNIT% %JACOCO_AGENT% %JACOCO_CLI% %SQLITE%) do if not exist %%f (echo [ERROR] Missing %%f & exit /b 1)

echo === Cleaning
if exist build rmdir /s /q build
rem dist\EduLudo.jar is NOT deleted here: it is replaced only at the end, after every test and check has passed
mkdir build\classes build\test-classes build\coverage 2>nul
if not exist dist mkdir dist

echo === Compiling application
rem javac argument files treat "\" as an escape character, so write the paths with "/"
(for /r src\main\java %%f in (*.java) do @(set "p=%%f" & echo "!p:\=/!")) > build\main-sources.txt
javac --release 17 -encoding UTF-8 -Xlint:all -cp "%SQLITE%" -d build\classes @build\main-sources.txt || (echo [ERROR] Compilation failed & exit /b 1)
xcopy /e /i /q /y src\main\resources build\classes >nul

echo === Compiling tests
(for /r src\test\java %%f in (*.java) do @(set "p=%%f" & echo "!p:\=/!")) > build\test-sources.txt
javac --release 17 -encoding UTF-8 -Xlint:all -cp "build\classes;%JUNIT%;%SQLITE%" -d build\test-classes @build\test-sources.txt || (echo [ERROR] Test compilation failed & exit /b 1)

echo === Running JUnit 5 tests (with JaCoCo coverage)
java -Djava.awt.headless=true -javaagent:%JACOCO_AGENT%=destfile=build\coverage\jacoco.exec -jar %JUNIT% execute --class-path "build\classes;build\test-classes;%SQLITE%" --scan-class-path --disable-banner --details=tree --reports-dir=build\test-reports || (echo [ERROR] Tests failed - the JAR was not built & exit /b 1)

echo === Running Swing interaction checks
java -Djava.awt.headless=true -Deduludo.ui.out=build\ui -javaagent:%JACOCO_AGENT%=destfile=build\coverage\jacoco.exec,append=true -cp "build\classes;build\test-classes;%SQLITE%" com.eduludo.Model.Iteration1Check || (echo [ERROR] Iteration 1 checks failed & exit /b 1)
java -Djava.awt.headless=true -Deduludo.ui.out=build\ui -javaagent:%JACOCO_AGENT%=destfile=build\coverage\jacoco.exec,append=true -cp "build\classes;build\test-classes;%SQLITE%" com.eduludo.Model.Iteration2Check || (echo [ERROR] Iteration 2 checks failed & exit /b 1)
rem The dialog checks open real windows (they close themselves), so they run with the display.
java -javaagent:%JACOCO_AGENT%=destfile=build\coverage\jacoco.exec,append=true -cp "build\classes;build\test-classes;%SQLITE%" com.eduludo.DialogDisplayCheck || (echo [ERROR] Dialog display checks failed & exit /b 1)
java -Deduludo.ui.out=build\ui -javaagent:%JACOCO_AGENT%=destfile=build\coverage\jacoco.exec,append=true -cp "build\classes;build\test-classes;%SQLITE%" com.eduludo.View.BonusCheck || (echo [ERROR] Bonus feature checks failed & exit /b 1)
java -javaagent:%JACOCO_AGENT%=destfile=build\coverage\jacoco.exec,append=true -cp "build\classes;build\test-classes;%SQLITE%" com.eduludo.Controller.BonusPlayCheck build\ui dark || (echo [ERROR] Bonus play check failed & exit /b 1)

echo === Coverage report (build\coverage\index.html)
java -jar %JACOCO_CLI% report build\coverage\jacoco.exec --classfiles build\classes --sourcefiles src\main\java --html build\coverage --csv build\coverage\coverage.csv --name EduLudo --quiet || (echo [ERROR] Coverage report failed & exit /b 1)
java -cp build\test-classes com.eduludo.tools.CoverageSummary build\coverage\coverage.csv

echo === Creating dist\EduLudo.jar (the game and the SQLite driver in one file)
mkdir build\jar-content
xcopy /e /i /q /y build\classes build\jar-content >nul
pushd build\jar-content
jar xf ..\..\%SQLITE% || (popd & echo [ERROR] could not unpack the SQLite driver & exit /b 1)
del /q META-INF\MANIFEST.MF
rem keep the SQLite native code for Windows, macOS and Linux (x86-64 / ARM64, 32-bit Windows); the rest only adds size
for %%d in (FreeBSD Linux-Musl) do if exist org\sqlite\native\%%d rmdir /s /q org\sqlite\native\%%d
for %%d in (ppc64 x86 arm armv6 armv7 riscv64) do if exist org\sqlite\native\Linux\%%d rmdir /s /q org\sqlite\native\Linux\%%d
if exist org\sqlite\native\Windows\armv7 rmdir /s /q org\sqlite\native\Windows\armv7
popd
jar --create --file build\EduLudo.jar --main-class com.eduludo.App -C build\jar-content . || (echo [ERROR] jar failed & exit /b 1)
move /y build\EduLudo.jar dist\EduLudo.jar >nul || (echo [ERROR] could not replace dist\EduLudo.jar ^(is the game running?^) & exit /b 1)
echo Done: dist\EduLudo.jar   (run with: java -jar dist\EduLudo.jar, or double-click it)

if /i "%~1"=="exe" (
    echo === Creating dist\EduLudo\EduLudo.exe with a bundled Java runtime
    where jpackage >nul 2>nul || (echo [ERROR] jpackage not found - it ships with JDK 17+ & exit /b 1)
    if exist dist\EduLudo rmdir /s /q dist\EduLudo
    if exist build\jpackage-input rmdir /s /q build\jpackage-input
    mkdir build\jpackage-input
    copy /y dist\EduLudo.jar build\jpackage-input\ >nul
    jpackage --type app-image --name EduLudo --app-version 3.0.0 --vendor "EduLudo Team Python" ^
        --input build\jpackage-input --main-jar EduLudo.jar --main-class com.eduludo.App ^
        --add-modules java.desktop,java.prefs,java.sql,java.logging,jdk.management --dest dist || (echo [ERROR] jpackage failed & exit /b 1)
    echo Done: dist\EduLudo\EduLudo.exe   ^(copy the whole dist\EduLudo folder - no Java install needed^)
)
endlocal
